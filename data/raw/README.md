# Raw OpenStreetMap data

`srm-neerukonda-osm-20261111.osm` is a local extract from the official OpenStreetMap API map endpoint, retrieved 11 November 2026 for the project-selected study-area box:

- West: 80.490° E
- South: 16.447° N
- East: 80.522° E
- North: 16.480° N

The box includes the mapped SRM University-AP campus and nearby connecting roads. It is a project study area, not an official campus boundary. The campus feature used for orientation is OSM way `692238225`; Nominatim returned an approximate center at 16.4624338° N, 80.5063794° E.

Source endpoint: `https://api.openstreetmap.org/api/0.6/map?bbox=80.490,16.447,80.522,16.480`. The extract contains the OSM XML returned by that request. Java parses it, splits road ways at shared OSM junction nodes, builds directed graph edges, validates the graph, and exports the JSON and GeoJSON files under `data/processed/`. The map response retains the source tags; the Java processor evaluates `highway`, access restrictions, direction, `maxspeed`, names, building height/levels, `amenity`, `shop`, `tourism`, `leisure`, `office`, and `landuse` where present.

Current raw counts are 4,986 nodes, 868 ways and 6 relations. The generated dataset metadata records the retained and excluded road classes, connected component sizes, edge speed provenance, fallback building heights, and any available closure-demo detour. See [`../processed/dataset-metadata.json`](../processed/dataset-metadata.json) for the full data dictionary and counts. The processed graph currently has 318 routing nodes, 792 directed edges and 397 physical road features; these are data-derived, not screenshot values.

Road inclusion policy: the processor accepts the common vehicle-oriented OSM highway classes and `track`, and excludes unsupported non-drivable highway classes plus explicit `no`, `private`, `permit`, `agricultural`, `forestry` and `customers` restrictions. OSM does not guarantee that every unrestricted `track` is public or paved, so this is explicitly recorded as a limitation. Roads with absent or unparseable `maxspeed` receive documented road-class estimates; there is no live traffic feed.

Attribution: © OpenStreetMap contributors. Data is available under the Open Database License (ODbL); see <https://www.openstreetmap.org/copyright>.

## Display-only visual context

The recoverable 5 km baseline is preserved in [`../baselines/visual-context-5km-20261111/`](../baselines/visual-context-5km-20261111/). It contains the original raw extract, generated assets, public assets, and SHA-256 inventory. The 8 km context is a separate extract retrieved from the OpenStreetMap API on 11 November 2026 (UTC). Its bounds are west 80.4149784° E, south 16.3750543° N, east 80.5970216° E, north 16.5519457° N, expanded around the unchanged study-area box. The fixed-size study area and routing box above remain unchanged.

The 8 km extract is stored at `srm-neerukonda-visual-context-20261112-8km.osm`; its acquisition record is `srm-neerukonda-visual-context-20261112-8km.manifest.json`. The fetcher makes sequential requests, caches successful responses by exact bounding box, retries only transient failures with bounded backoff, and subdivides oversized map requests. Four parent requests returned HTTP 400 with the OSM API body `You requested too many nodes (limit is 50000). Either request a smaller area, or use planet.osm`; they were subdivided into sixteen successful tile responses. The final cache-only replay made zero network requests and reused all sixteen successful tiles. The manifest records tile bounds, statuses, response sizes, split outcomes, element counts, retrieval time, source, and attribution.

The merged raw context contains 288,248 nodes, 62,373 ways, and 89 relations, deduplicated by OSM element type and ID while preserving the source XML geometry and tags. Java derives 51,332 additional building footprints, 8,829 context-only drivable road ways, 511 land-use features, and 14 crossing nodes after removing features already present in the core data. The building layer uses OSM heights or levels where tagged; 50,820 footprints use the documented deterministic display-only fallback. OSM has no `lane_markings=yes` ways in this context, so no lane-marking geometry is emitted. These assets live separately under `data/processed/visual-context/` and `frontend/public/map-data/visual-context/`; they never enter the routing nodes or edges, snapping index, route calculations, or closure state. OSM coverage remains uneven, especially in less-mapped areas beyond the campus and nearby settlements, and no synthetic geography is added.

Attribution: © OpenStreetMap contributors. Data is available under the Open Database License (ODbL); see <https://www.openstreetmap.org/copyright>. The separately saved 5 km baseline remains recoverable and unchanged.

Attribution: © OpenStreetMap contributors. Data is available under the Open Database License (ODbL); see <https://www.openstreetmap.org/copyright>.
