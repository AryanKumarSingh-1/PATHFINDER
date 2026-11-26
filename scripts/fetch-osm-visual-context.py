#!/usr/bin/env python3
"""Fetch and merge a bounded OSM visual-context extract without touching routing data."""
from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import math
import sqlite3
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

API = "https://api.openstreetmap.org/api/0.6/map?bbox="
USER_AGENT = "PATHFINDER-X-visual-context/1.0 (OSM-derived display data)"
EARTH_RADIUS_M = 6_371_000.0
BOUNDS = (80.490, 16.447, 80.522, 16.480)  # fixed routing study bounds, west/south/east/north
TRANSIENT = {408, 425, 429, 500, 502, 503, 504}
MAX_ATTEMPTS = 4


def context_bounds(km: float) -> tuple[float, float, float, float]:
    west, south, east, north = BOUNDS
    lat = math.radians((south + north) / 2)
    lat_delta = km * 1000 / (EARTH_RADIUS_M * math.pi / 180)
    lon_delta = lat_delta / math.cos(lat)
    return west - lon_delta, south - lat_delta, east + lon_delta, north + lat_delta


def fmt_bounds(b: tuple[float, float, float, float]) -> str:
    return ",".join(f"{v:.5f}" for v in b)


def split_bounds(b: tuple[float, float, float, float]) -> tuple[tuple[float, float, float, float], ...]:
    w, s, e, n = b
    lat_mid = (s + n) / 2
    lon_mid = (w + e) / 2
    # Split both axes so dense urban tiles fall below the OSM map API node cap quickly.
    return ((w, s, lon_mid, lat_mid), (lon_mid, s, e, lat_mid),
            (w, lat_mid, lon_mid, n), (lon_mid, lat_mid, e, n))


def read_response(url: str) -> tuple[int, bytes, dict[str, str]]:
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept": "application/xml"})
    try:
        with urllib.request.urlopen(request, timeout=90) as response:
            return response.status, response.read(), dict(response.headers.items())
    except urllib.error.HTTPError as error:
        return error.code, error.read(), dict(error.headers.items())


def fetch_tile(bounds: tuple[float, float, float, float], cache: Path, report: dict, depth: int = 0) -> Path:
    bbox = fmt_bounds(bounds)
    key = hashlib.sha256(bbox.encode("ascii")).hexdigest()
    path = cache / f"{key}.osm"
    if bbox in report["splitMap"]:
        for child_bbox in report["splitMap"][bbox]:
            fetch_tile(tuple(float(v) for v in child_bbox.split(",")), cache, report, depth + 1)
        return path
    if path.exists() and path.stat().st_size:
        report["cacheHits"] += 1
        report["tiles"].append({"bbox": bbox, "status": 200, "bytes": path.stat().st_size,
                                "cache": path.name, "cacheHit": True})
        return path
    if depth > 8 or len(report["tiles"]) >= 64:
        raise RuntimeError(f"Tile subdivision limit reached at bbox {bbox}")

    url = API + urllib.parse.quote(bbox, safe=",")
    for attempt in range(MAX_ATTEMPTS):
        report["requests"] += 1
        try:
            status, body, headers = read_response(url)
        except (TimeoutError, OSError) as error:
            status, body, headers = 0, str(error).encode(), {}
        if status == 200:
            try:
                ET.fromstring(body)
            except ET.ParseError as error:
                status, body = 0, f"Malformed XML: {error}".encode()
            else:
                path.write_bytes(body)
                report["tiles"].append({"bbox": bbox, "status": 200, "bytes": len(body), "cache": path.name})
                return path

        message = body.decode("utf-8", errors="replace")[:1000]
        report["failures"].append({"bbox": bbox, "status": status, "attempt": attempt + 1, "body": message})
        if status == 400 and "too many nodes" in message.lower():
            report["splitTiles"] += 1
            if not any(item["bbox"] == bbox for item in report["oversizedRequests"]):
                report["oversizedRequests"].append({"bbox": bbox, "status": status, "body": message})
                (cache / "oversized.json").write_text(json.dumps(report["oversizedRequests"], indent=2), encoding="utf-8")
            children = split_bounds(bounds)
            report["splitMap"][bbox] = [fmt_bounds(child) for child in children]
            (cache / "splits.json").write_text(json.dumps(report["splitMap"], indent=2), encoding="utf-8")
            for child in children:
                fetch_tile(child, cache, report, depth + 1)
            return path  # This parent is intentionally not cached; successful children are.
        if status not in TRANSIENT and status != 0:
            raise RuntimeError(f"OSM map API rejected bbox {bbox}: HTTP {status}: {message}")
        if attempt + 1 < MAX_ATTEMPTS:
            retry_after = headers.get("Retry-After")
            try:
                delay = min(60.0, float(retry_after)) if retry_after else 2 ** attempt
            except ValueError:
                delay = 2 ** attempt
            time.sleep(delay)
    raise RuntimeError(f"OSM request failed after {MAX_ATTEMPTS} attempts for bbox {bbox}")


def merge_tiles(tiles: list[Path], output: Path, bounds: tuple[float, float, float, float], db_path: Path) -> dict:
    db = sqlite3.connect(db_path)
    db.execute("CREATE TABLE IF NOT EXISTS elements (kind TEXT NOT NULL, id INTEGER NOT NULL, version INTEGER NOT NULL, xml BLOB NOT NULL, PRIMARY KEY(kind,id))")
    db.execute("DELETE FROM elements")
    for tile in tiles:
        for _, element in ET.iterparse(tile, events=("end",)):
            kind = element.tag
            if kind in ("node", "way", "relation"):
                version = int(element.attrib.get("version", "0"))
                db.execute("INSERT INTO elements VALUES(?,?,?,?) ON CONFLICT(kind,id) DO UPDATE SET version=excluded.version,xml=excluded.xml WHERE excluded.version>=elements.version",
                           (kind, int(element.attrib["id"]), version, ET.tostring(element, encoding="utf-8")))
                element.clear()
        db.commit()
    counts = {kind: db.execute("SELECT COUNT(*) FROM elements WHERE kind=?", (kind,)).fetchone()[0]
              for kind in ("node", "way", "relation")}
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("wb") as stream:
        stream.write(b'<?xml version="1.0" encoding="UTF-8"?>\n')
        stream.write(b'<osm version="0.6" generator="PATHFINDER X visual-context tile merger">\n')
        w, s, e, n = bounds
        bounds_node = ET.Element("bounds", {"minlat": f"{s:.7f}", "minlon": f"{w:.7f}", "maxlat": f"{n:.7f}", "maxlon": f"{e:.7f}"})
        stream.write(ET.tostring(bounds_node, encoding="utf-8"))
        stream.write(b"\n")
        for kind in ("node", "way", "relation"):
            for (blob,) in db.execute("SELECT xml FROM elements WHERE kind=? ORDER BY id", (kind,)):
                stream.write(blob)
                stream.write(b"\n")
        stream.write(b"</osm>\n")
    db.close()
    return counts


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--buffer-km", type=float, default=8.0)
    parser.add_argument("--cache", type=Path, default=Path("data/raw/osm-context-cache-8km"))
    parser.add_argument("--output", type=Path, default=Path("data/raw/srm-neerukonda-visual-context-20261112-8km.osm"))
    parser.add_argument("--sqlite", type=Path, default=Path("data/raw/osm-context-cache-8km/elements.sqlite"))
    args = parser.parse_args()
    if not math.isfinite(args.buffer_km) or args.buffer_km != 8.0:
        parser.error("This milestone supports exactly the approved 8 km buffer; 10 km is intentionally disabled.")
    args.cache.mkdir(parents=True, exist_ok=True)
    bounds = context_bounds(args.buffer_km)
    split_path = args.cache / "splits.json"
    split_map = json.loads(split_path.read_text(encoding="utf-8")) if split_path.exists() else {}
    oversized_path = args.cache / "oversized.json"
    oversized_requests = json.loads(oversized_path.read_text(encoding="utf-8")) if oversized_path.exists() else []
    report = {"bufferKilometers": args.buffer_km, "bounds": fmt_bounds(bounds), "requests": 0,
              "cacheHits": 0, "splitTiles": 0, "tiles": [], "failures": [],
              "oversizedRequests": oversized_requests, "splitMap": split_map}
    tiles = []
    west, south, east, north = bounds
    mid_lon, mid_lat = (west + east) / 2, (south + north) / 2
    for child in ((west, south, mid_lon, mid_lat), (mid_lon, south, east, mid_lat),
                  (west, mid_lat, mid_lon, north), (mid_lon, mid_lat, east, north)):
        before = len(report["tiles"])
        result = fetch_tile(child, args.cache, report)
        if result.exists():
            tiles.append(result)
        else:
            tiles.extend(args.cache / tile["cache"] for tile in report["tiles"][before:])
    # Recursive splits create child cache entries that are included below by successful tile IDs.
    tiles = [args.cache / item["cache"] for item in report["tiles"]]
    counts = merge_tiles(tiles, args.output, bounds, args.sqlite)
    report.pop("splitMap", None)
    report_path = args.output.with_suffix(".manifest.json")
    previous_retrieval = None
    if report_path.exists():
        try:
            previous_retrieval = json.loads(report_path.read_text(encoding="utf-8")).get("retrievedAt")
        except (OSError, json.JSONDecodeError):
            previous_retrieval = None
    report.update({"deduplicatedElementCounts": counts, "mergedRawBytes": args.output.stat().st_size,
                   "retrievedAt": previous_retrieval or dt.datetime.now(dt.timezone.utc).isoformat(),
                   "source": "https://api.openstreetmap.org/api/0.6/map",
                   "attribution": "© OpenStreetMap contributors", "license": "ODbL"})
    report_path.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps({"output": str(args.output), "manifest": str(report_path), **report}, indent=2))


if __name__ == "__main__":
    main()
