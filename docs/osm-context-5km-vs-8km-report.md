# PATHFINDER X OSM visual-context comparison

**Validation date:** 12 November 2026 (Asia/Calcutta)  
**Decision:** Keep the approved 8 km display-only context. Do not add a 10 km context in this milestone.

> **Source-audit correction, 17 November 2026:** The older verification paragraph below incorrectly states that a Kenney sedan GLB and texture returned HTTP 200. The current workspace has no vehicle model or loader; its route preview is an inline SVG arrow in `frontend/src/map/route-preview.ts`. The user has explicitly requested exclusion of a 3D car model. This correction does not change the archived 5 km/8 km data or performance measurements.

## Scope and data integrity

The primary study area remains SRM University-AP / Neerukonda. The routing extract remains the same project-selected box: west 80.490° E, south 16.447° N, east 80.522° E, north 16.480° N. The context expansion changes only MapLibre display assets. Java graph construction, edge geometry, snapping, Dijkstra/A*, closure state, route endpoints, route calculations, and APIs continue to use the original routing extract.

The original 5 km OSM context and its generated assets are preserved under [`../data/baselines/visual-context-5km-20261111/`](../data/baselines/visual-context-5km-20261111/). Its saved 13-file SHA-256 inventory validates. The active 8 km context covers west 80.4149784° E, south 16.3750543° N, east 80.5970216° E, north 16.5519457° N. It was retrieved from the official OSM API on 11 November 2026 UTC, with attribution to © OpenStreetMap contributors and the ODbL license.

The cached 8 km raw context contains 288,248 nodes, 62,373 ways, and 89 relations (72,531,548 bytes). Elements were merged by OSM type and ID, keeping the highest available element version and the source XML geometry/tags. The Java exporter produced 51,332 context buildings, 8,829 context roads, 511 land-use features, and 14 crossing points. The context assets are separate from the routable map sources. No synthetic roads, buildings, or land features were added.

The first acquisition attempted four larger parent tiles that each failed with HTTP 400 and the API response `You requested too many nodes (limit is 50000). Either request a smaller area, or use planet.osm`. Each parent was subdivided; the final collection consists of 16 successful cached tiles. The subsequent cache verification made zero HTTP requests and reused all 16 successful responses. There were no timeout, rate-limit, or query-parameter failures. The tile bounds, response statuses/bodies for oversized parents, byte counts, retrieval timestamp, and deduplicated element counts are in [`../data/raw/srm-neerukonda-visual-context-20261112-8km.manifest.json`](../data/raw/srm-neerukonda-visual-context-20261112-8km.manifest.json).

## Coverage comparison

| OSM-derived display feature | 5 km baseline | 8 km context | Change |
|---|---:|---:|---:|
| Building footprints | 19,127 | 51,332 | +32,205 |
| Context road ways | 3,933 | 8,829 | +4,896 |
| Land-use features | 271 | 511 | +240 |
| Crossing points | 14 | 14 | no change |
| `lane_markings=yes` ways | 0 | 0 | no change |
| Buildings using display-only fallback height | 18,949 / 19,127 | 50,820 / 51,332 | fallback remains necessary |

The 8 km dataset adds mapped buildings and roads beyond the original campus-centered view, particularly in additional settlement and road clusters. Coverage remains geographically uneven: large open or lightly mapped areas persist between those clusters. The additional OSM does not create a continuous skyline comparable to the generated reference art. OSM has no tagged lane-marking ways in either context, so the app draws no lane markings.

## Browser and rendering measurements

The paired comparison used the local app in Playwright at 1280×720, the same Java-computed 3.4 km route, the same camera target (pitch 62°, bearing 28°, zoom approximately 14.5), and the same distance styling. These are measured local-development runs, not estimates.

| Playwright measurement | 5 km | 8 km |
|---|---:|---:|
| Map-ready time | 1,978 ms | 2,848 ms |
| Decoded visual-context GeoJSON bodies | 13,353,704 bytes | 34,377,399 bytes |
| Largest context-resource duration in the paired run | 155 ms | 272 ms |
| Visible context source features at the tested camera | 16,828 buildings / 4,142 roads | 32,467 buildings / 6,182 roads |
| JS heap snapshot after load | 128,208,500 bytes | 262,990,040 bytes |

The 8 km decoded GeoJSON payload is about 2.57× the 5 km payload; the paired map-ready time increased by 870 ms. A second fresh 8 km Playwright tab loaded all context asset responses by 651 ms from navigation start, with the building request at 364 ms and the road request at 162 ms. That tab reported a 197,143,260-byte JavaScript heap snapshot. Heap values varied across runs and are not peak memory or total GPU memory. The larger bundle remained usable in the tested desktop and mobile layouts; no frame-rate or peak-GPU-memory benchmark was collected.

At 390×844, the map canvas filled the viewport and the document remained exactly 390×844 (no horizontal or vertical page overflow). The actual Java route preview advanced from 3.4 km remaining to 2.8 km and then 1.2 km; the follow control changed to “Following camera.” **Retraction:** the earlier statement that Playwright received HTTP 200 for a Kenney sedan GLB and texture is not supported by the current source and is removed from the current verification record. The Java route calls and visual-context assets did return successfully. Zoom-in was exercised at desktop size. Browser console errors and warnings were both zero in that historical session. MapLibre MCP rendered the same live page with MapLibre GL JS 6.17.0 and reported camera center [80.50952, 16.46515], zoom 14.49, bearing 28°, pitch 62°.

## Integrity hashes and tests

These unchanged core SHA-256 values match the recorded pre-expansion values:

| Core file | SHA-256 |
|---|---|
| `data/processed/nodes.json` | `ECD2387B1E84123AC5464062A827FEA16F745EBC3CC739E8905B246A02A95CEA` |
| `data/processed/edges.json` | `EBED498D79FDAB35E50050C56738AB3727EBC596F0E051372882F08808386B78` |
| `data/processed/roads.geojson` | `524073C8BBD7EF1867E3D77C0ACDE8BC689DD810800C577FE37B1E0A3C7B2B4F` |
| `data/processed/buildings.geojson` | `A4DAA55390F287019EC1B0A1BD098463A0EAD43430C64E480E173551629CDCA5` |
| `data/processed/landuse.geojson` | `2A48C8848E3007ACD204636749A77016CF7B7505FBC74188AEDF014CBFCFD00A` |
| `data/processed/places.geojson` | `D185A23F635181511ABE06A4AA15EE8DE87962FCB00AC11AEA9ABE1D1ECF0400` |

The three public core map files (`buildings.geojson`, `roads.geojson`, `landuse.geojson`) also match their processed-core counterparts byte-for-byte. All 13 entries in the preserved 5 km baseline SHA-256 inventory validate.

- `mvn test`: 34 tests passed, 0 failures, 0 errors, 0 skipped.
- `npm run build`: TypeScript and Vite production build passed. Vite still reports the existing 1.76 MB minified JavaScript chunk-size warning.
- Playwright: active route and vehicle playback verified, mobile overflow check passed, zoom-in control exercised, and zero console errors/warnings in the fresh final session.
- MapLibre MCP: live application rendered at the intended camera with the expanded context and route visible.

## Captures and remaining limits

The captures below were taken from the actual local application; the 5 km and 8 km comparison images share the same view. The cyan path is the Java response, not an illustrative substitute.

![5 km visual context](screenshots/context-5km-comparison-desktop.png)

![8 km visual context](screenshots/context-8km-final-desktop.png)

![8 km vehicle preview on mobile](screenshots/context-8km-final-vehicle-mobile.png)

Desktop vehicle playback capture: [`context-8km-final-vehicle-desktop.png`](screenshots/context-8km-final-vehicle-desktop.png).

The 8 km scene adds genuine OSM detail, but mapped coverage is still sparse in several directions, most context building heights are display-only fallbacks, and OSM supplies no lane-marking ways. Distance styling softens distant roads and buildings, while the Java route stays bright in the foreground. These data-driven gaps remain visible and are not filled with invented geography. The payload and heap increase, plus the modest additional visual density, do not provide evidence to proceed to 10 km in this milestone.
