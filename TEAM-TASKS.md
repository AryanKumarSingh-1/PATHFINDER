# Team Tasks

The four roles follow the V3 scope and share the frozen [`API-CONTRACT.md`](API-CONTRACT.md). Integrate by milestone; do not rename response fields independently.

| Member | Ownership | Deliverables |
|---|---|---|
| 1 — Graph and Dijkstra | Immutable graph model, Java OSM graph construction, loader/validator, Dijkstra and reconstruction | Valid directed graph, stable IDs, correctness tests |
| 2 — A*, snapshots and simulation | A* admissibility, `GraphManager`, closures, benchmark service and API | Snapshot-safe routes, closure/reroute behavior, fair metrics |
| 3 — Frontend and visual design | Vite, TypeScript, MapLibre, Night Cyan/Ops Neon, four screens and interactions | Java route visible on map, all visible controls wired |
| 4 — OSM and integration | Bounded OSM provenance, dataset quality, integration/smoke testing and demo documents | Reproducible source extract, matching graph/GeoJSON IDs, demo readiness |

The Java graph builder remains the graph-construction authority even when data-import support is shared across roles.
