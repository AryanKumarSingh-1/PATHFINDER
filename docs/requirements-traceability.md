# PATHFINDER X Requirement Traceability

The sole project specification is [`PATHFINDER_X_FINAL_V3.md`](../PATHFINDER_X_FINAL_V3.md). The REST schema is frozen in [`API-CONTRACT.md`](../API-CONTRACT.md). The checklist below maps its requirements to this implementation and to evidence collected during this build; it does not replace either source document.

## Requirement-to-module map

| V3 requirement | Implementation | Verification / status |
|---|---|---|
| Java 17+, Maven, Javalin 7, Jackson, JUnit; Vite, TypeScript, MapLibre; loopback local server | `pom.xml`, `frontend/package.json`, `frontend/vite.config.ts`, `src/main/java/com/pathfinderx/Main.java`, `run*.bat` | Java and Vite servers responded in Playwright. Current npm build passes. Maven is not installed in the current shell, so Java tests could not be rerun in this audit; see the dated surefire reports below. |
| Frozen REST paths, request/response fields, error envelope and graph versions | `API-CONTRACT.md`, `src/main/java/com/pathfinderx/api/*`, `dto/*`, `frontend/src/api.ts` | Integration tests cover routes, comparison, closures and error handling; browser requests to route, compare and closure endpoints returned 200. No `/api/places` alias exists. |
| Java construction of graph from actual bounded OSM data; reproducible geometry export and provenance | `src/main/java/com/pathfinderx/data/OsmDataProcessor.java`, `scripts/process-osm.bat`, `data/raw/*`, `data/processed/*` | Processor reran successfully from saved official OSM XML: 318 nodes, 792 directed edges, 397 physical roads, 609 building footprints, 22 places, 57 land-use features. Counts and assumptions are documented. |
| Directed immutable graph, validation, no accidental component loss, safe heuristic eligibility | `src/main/java/com/pathfinderx/{model,graph}/*`, `src/test/java/com/pathfinderx/{graph,data}/*` | Graph/loader tests pass; real-data test passes; six source components are recorded; edge-distance validation marks Haversine safe. |
| Java Dijkstra, A*, reconstruction, cost modes, metrics and admissible heuristic | `src/main/java/com/pathfinderx/algorithm/*`, `service/RouteService.java` | Historical test reports cover known/equal/unreachable/one-way/same-node/closure cases and A* equivalence (34 tests, 12 Nov 2026). Live Java requests returned route metrics and Arena comparison results in this audit. |
| Java snapping to the nearest valid road node | `graph/SpatialIndex.java`, `service/SnapService.java`, `api/SnapController.java`, `frontend/src/map/map-view.ts`, `frontend/src/main.ts` | Playwright clicked the source-pick control and map canvas; `/api/snap` returned a real OSM node 124 m away and the form updated. |
| GraphManager-only runtime closures and immutable versioned snapshots | `graph/GraphManager.java`, `graph/GraphSnapshot.java`, `service/SimulationService.java`, `api/SimulationController.java` | Java tests and live browser closure/reset pass. The sample selected a real mapped edge, changed the route from 1.9 km to 3.4 km, added 1.5 km, advanced the graph version, then reset to zero closed features. |
| Fair Dijkstra/A* comparison on the same snapshot | `service/RouteComparisonService.java`, `dto/CompareResponse.java`, Algorithm Arena in `frontend/src/main.ts` | Integration tests pass; Playwright `/api/compare` returned 200 and the right HUD showed two medians, node counts, equal path cost, two warm-ups and seven alternating measurements. |
| Map data and returned route display only; no client-side route search | `api/MapController.java`, `frontend/src/api.ts`, `frontend/src/map/map-view.ts` | Playwright confirmed roads/buildings/places/land-use loads and route request returned 200. Browser snapped to Java; map draws Java-returned route geometry. |
| Explorer Night Cyan default, Ops Neon alternate, shared four-view shell, Places, route summary and HUD | `frontend/src/main.ts`, `frontend/src/theme.ts`, `frontend/src/style.css` | Playwright captured all four views in both themes at 1280×720; it also exercised navigation, Java route metrics, closure/reset, corridor search, and mobile panel controls. |
| Honest visual data, estimates, simulation labels and OSM attribution | `frontend/src/main.ts`, `frontend/src/map/map-view.ts`, `data/processed/dataset-metadata.json`, `README.md`, `docs/data-dictionary.md` | Visible attribution; fallback building-height legend says `Building heights partly estimated for display`; UI labels assumed speeds and simulated closures. No traffic chart or fabricated analytics. |
| Bounded-data limitation documented rather than filling missing geometry | `docs/visual-reference.md`, `docs/architecture.md`, `docs/data-dictionary.md` | The saved extract is sparse compared with the cinematic stills; documentation records exact counts, components, camera/render approach, and why no blocks/roads are invented. |
| Student-facing architecture, data dictionary, demo and viva | `docs/architecture.md`, `docs/data-dictionary.md`, `docs/demo-script.md`, `docs/viva-preparation.md`, `TEAM-TASKS.md` | Written against the implementation and current data counts. |

## Ordered V3 milestone status

1. **Empty-folder application skeleton — verified.** Java/Javalin, Vite shell, loopback health endpoint and production-style serving exist.
2. **Models, loader, validator and labelled fixtures — verified.** Immutable model objects and fixture tests exist; fixture data stays outside runtime OSM data.
3. **Dijkstra and route reconstruction — verified.** Directed, deterministic paths, route geometry and cost metrics are tested.
4. **GraphManager and A* — verified.** Versioned snapshots, closures, safe Haversine/zero fallback and fastest-mode validation are tested.
5. **Frozen route/snap API and first Java-to-map flow — verified against real OSM.** The demo pair is not sourced from the synthetic fixture; the browser sends API requests and shows Java results.
6. **OSM import and quality gates — verified.** Java imports the saved bounded extract, exports stable IDs/GeoJSON, records assumptions and reports component sizes.
7. **3D extrusions, Night Cyan map, restrained route highlight and HUD — implemented and rendered.** Ordinary OSM roads have no glow. Runtime style passed MapLibre MCP validation and the live page rendered through MapLibre MCP. OSM density remains too sparse for the reference skyline.
8. **Comparison and closure/reroute — verified.** Tests and Playwright show real version change, alternate route, closure layer and reset.
9. **Source-backed Places — implemented.** POIs, category filters, source details, and the optional Java route-corridor endpoint are present. Browser searches at 100/250/500 m returned OSM-backed results.
10. **Build, interaction, documentation and visual review — core gates verified; final captures refreshed after the last UI fixes.** See the test evidence below. A later design pass could further tune cinematic skyline similarity, but cannot add unverified geometry.

## Verification record

- `mvn test` was attempted on 17 Nov 2026 but could not start: PowerShell reports `mvn` is not recognized, and this project has no Maven wrapper. The existing Surefire XML files are dated 12 Nov 2026 and aggregate to 34 tests, 0 failures, 0 errors, and 0 skipped. They are historical evidence, not a fresh test run.
- `npm run build` passed on 17 Nov 2026 after the responsive HUD fix. Vite reports a 1,158,453-byte minified app JS chunk (~315.03 kB gzip), a 520,114-byte map worker, and a 112,504-byte CSS file; it emits the existing >500 kB chunk advisory.
- Playwright on 17 Nov 2026: Java health, graph, map data, route, compare, closures/reset and corridor endpoints responded HTTP 200. All four views were captured in Night Cyan and Ops Neon at 1280×720. The 390×844 and 768×1024 expanded-panel overlap checks passed after the CSS fix. No console errors or warnings were observed during the desktop interactions.
- MapLibre MCP on 17 Nov 2026: the sanitized current runtime style passed `validate_style`; `render_page` drew the live application at 1280×720 with the actual OSM context, Java route and panels.
- Current captures and runtime style: see `docs/screenshots/audit-current-*` and `docs/runtime-maplibre-style-current.json`.
- The route preview is intentionally an inline SVG DOM arrow, not a GLB/GLTF vehicle. The user requested removal of the 3D car model; Three.js dependencies and the misleading model-readiness stub have been removed. Playback and camera follow remain.
