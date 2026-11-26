# PATHFINDER X — Dual-reference visual QA

## Current source audit and verification — 17 November 2026

This addendum supersedes earlier status statements where they conflict with the source that is in the workspace now. **Correction:** earlier reports incorrectly said that a Kenney GLB sedan and texture loaded. The current `frontend/src/map/route-preview.ts` uses an inline SVG navigation arrow rendered by a DOM `Marker`; it has no vehicle model loader. The user has now explicitly requested that a 3D car model be excluded. The arrow still advances along the Java route and the follow camera works. The unused Three.js dependencies, empty custom-WebGL wrapper, and fake model-readiness flag have been removed.

The current visual refinement removes ordinary-road glow, uses matte blue-grey extrusions and a 3.5 px cyan Java route core with a low-opacity 7 px halo. A mobile overlap was found during source-level audit: the expanded controls panel covered the expanded route-preview HUD. A CSS rule now moves the HUD above the drawer when controls are expanded and preview is idle.

| Current check | Measured result |
|---|---|
| Frontend build | `npm run build` passed after the model cleanup. The minified app JS is 1,158,130 bytes (~314.94 kB gzip), the worker is 520,114 bytes, and CSS is 112,504 bytes. Vite emits its existing >500 kB chunk warning. |
| User-directed 3D car removal | The frontend has no GLB/GLTF/BIN assets, Three.js package, model loader, `modelReady` flag, or custom MapLibre layer. Playwright found zero custom layers and zero model-asset requests; one SVG navigation arrow remained. Its Java-route preview advanced from 1.9 km to 1.8 km in 1.6 seconds and reset to 1.9 km. See [post-removal capture](screenshots/route-preview-no-3d-car-1280x720.png). |
| Java tests | `mvn test` was attempted but could not start because `mvn` is not installed in this shell; no Maven wrapper is present. The dated 12 Nov Surefire XML files show 34 tests, 0 failures/errors/skips; this is not a fresh run. |
| Java route and preview | `POST /api/route` returned a 1.9 km, 11-edge A* route (63 nodes explored). At 4×, the arrow HUD changed from 1.9 km to 1.8 km in 1.6 seconds. Follow mode moved the camera to the arrow at zoom 17.5 and pitch 62°. |
| Closure and reset | Closing `osm-way-692238234-segment-2-forward` and its paired direction changed the Java route from 1.9 km to 3.4 km (+1.5 km); reset returned `closedEdgeIds` to empty. API calls returned 200. |
| Algorithm Arena | `/api/compare` returned 200 with equal 1.9 km path costs, 102 median explored nodes for Dijkstra and 63 for A*. This run measured 0.144 ms and 0.132 ms; timings vary. |
| Places corridor | The default radius is 250 m. Java returned 5 OSM places at 100 m, 20 at 250 m, and 22 at 500 m; every request returned 200. |
| Screens and themes | All four views were captured in Night Cyan and Ops Neon at 1280×720. Explorer was also captured at 1920×1080, 1600×900, 1366×768, 1280×720, 768×1024, and 390×844. No horizontal overflow was measured. |
| Expanded mobile panel | At 390×844, left panel y=395–834 and HUD y=240–362, with 33 px separation. At 768×1024, panel y=461–1014 and HUD y=323–445, with 16 px separation. Both intersections were false. |
| Fresh map load | Playwright measured 4,840 ms from navigation to `map.loaded()`, 34,380,737 bytes of encoded visual-context GeoJSON and 179,816,633 bytes JS heap after one further second. This is a fresh-run observation, not a controlled comparison to the 12 Nov paired test. |
| Terrain requests | The first camera adjustment cancelled 9 obsolete Terrarium tile requests with `ERR_ABORTED`; 45 tile requests returned HTTP 200 and `map.areTilesLoaded()` became true. This was request cancellation during camera movement, not an HTTP tile failure. |
| Browser and MapLibre | The captured desktop interactions had 0 console errors/warnings. MapLibre MCP validated the sanitized current style and rendered the live page at 1280×720. The actual OSM scene remains visibly sparse around parts of the route. |
| Routing data integrity | Current SHA-256 values for all six core processed files match the values in the 8 km report; routing dataset and GraphManager behavior were not edited in this visual pass. |

Current captures: [Explorer overview](screenshots/audit-current-explorer-night-cyan-1280x720.png), [Explorer close-up](screenshots/audit-current-explorer-closeup-night-cyan-1280x720.png), [moving route arrow](screenshots/audit-current-vehicle-playing-follow-1280x720.png), [expanded mobile controls](screenshots/audit-current-mobile-explorer-expanded-fixed-390x844.png), [Arena](screenshots/audit-current-arena-night-cyan-1280x720.png), [Simulations detour](screenshots/audit-current-simulations-night-cyan-detour-1280x720.png), and [Places 250 m](screenshots/audit-current-places-night-cyan-250m-1280x720.png). All current captures are listed by their `audit-current-*` prefix in `docs/screenshots/`.

The app matches the dashboard organization and understated palette direction, but this review does **not** establish pixel parity with the references. Real OSM still has no continuous high-rise skyline or tagged lane-marked roads here. The route's actual shape is not the reference illustration's horizon-leading S curve, and the current moving marker is the intentionally retained 2D arrow.

**Review date:** 12 November 2026 (Asia/Calcutta)  
**Application:** http://127.0.0.1:5173/ with Java API on http://127.0.0.1:7070/  
**Visual references:** Tiny_3D_City_v2.html (3D scene) and Pathfinder X – Live (dashboard composition), supplemented by the four approved Gemini desktop screenshots, mobile preview reference, and sampled frames from both showcase videos.

## What was compared

| Reference element | Current PATHFINDER X result | Difference that remains |
|---|---|---|
| Dark cinematic city, blue horizon, fog and ambient depth | Night Cyan has a blue atmosphere; Ops Neon shifts the horizon and glass surfaces to purple/magenta. The scene still uses one MapLibre renderer. | At route-fit framing, mapped features are concentrated around SRM and neighboring mapped areas; broad sparse patches remain. The scene cannot form the references' continuous synthetic skyline without invented geometry. |
| Extruded buildings with lit windows | Java-generated visual-context assets render genuine OSM building footprints, with source heights/levels where present and the documented display-only fallback elsewhere. | 50,820 of 51,332 8 km context buildings use fallback heights. There are no mapped facade/window details, and no window pattern or artificial buildings were added. |
| Glowing roads and cyan route tube | Core and context OSM roads are styled by hierarchy and distance; a cyan highlight follows Java's returned route geometry. A magenta path appears only when Java returns a distinct alternative. | OSM contains no lane_markings=yes ways in this extract. The actual route bends across the map and does not have the reference art's horizon-directed shape. |
| Closure warning and detour | The selected Java-closed OSM edge receives an amber simulated-closure marker; the cyan detour and comparison metrics come from Java. | The scene does not add fabricated barricades, hazard stripes, or traffic to imitate the reference's closure illustration. |
| Dashboard shell, navigation and glass panels | Explorer, Algorithm Arena, Simulations, and Places share the top navigation and floating left/right panels. Night Cyan and Ops Neon were exercised across the screens. | Dense mobile UI necessarily uses a compact, expandable left panel and shorter result card than the desktop reference. |
| Places corridor results | The 100 m, 250 m, and 500 m choices call Java's /api/map/places/near-route; result names, categories and OSM IDs come from the current OSM dataset. | The Pathfinder X – Live static mockup does not include a distinct Places screenshot for direct pixel comparison. |
| Route preview indicator | The inline SVG arrow remains on the shared map and advances along the Java route. Follow camera and reset were exercised. | No 3D car model is included, per the current user request. |

## Playwright verification

| Area | Measured result |
|---|---|
| Desktop views | Explorer, Algorithm Arena, Simulations, and Places were captured at 1280×720. Both Night Cyan and Ops Neon have captures for all four views; Simulations captures include a Java-calculated closure detour. |
| Mobile views | All four screens were inspected/captured at 390×844. documentElement and body stayed 390×844; no page overflow was observed. The left panel remains expandable. |
| Mobile overlap regression | Before the fix, expanding the Places panel while the expanded playback HUD was open caused a 123 px vertical overlap. After the CSS adjustment the panel occupied y=395–834 and the HUD y=269–391 at 390×844, with 0 px overlap. The left and right cards remain separated. |
| Java route | Explorer calculated a 1.9 km, 11-directed-edge A* route with 63 nodes explored; the route and metrics displayed in the UI came from Java. |
| Preview arrow | At 4× playback, after two seconds the progress HUD showed 11.3% and remaining distance moved from 1.9 km to 1.7 km. Follow mode tracked the SVG arrow; reset returned progress to 0% and distance to 1.9 km. The follow toggle remained enabled across reset. |
| Road closure | Closed OSM edge osm-way-692238234-segment-2-forward with its paired direction. Java recalculated the route from 1.9 km to 3.4 km (+1.5 km); the warning marker appeared on the mapped road. Reset returned closedEdgeIds to empty. |
| Algorithm Arena | Java returned equal 1.9 km path costs, with 102 median nodes explored for Dijkstra and 63 for A*. The latest desktop capture measured 0.076 ms for Dijkstra and 0.067 ms for A*; timing is run-dependent and varied in earlier captures. |
| Places corridor | Java endpoint returned 5 OSM places at 100 m, 20 at 250 m, and 22 at 500 m. The 250 m default was present on a fresh app load. All three POST /api/map/places/near-route requests returned HTTP 200. |
| App/API health | GET /api/health returned 200, dataset srm-neerukonda-osm-20261111, 318 nodes, 792 directed edges, and no warnings. The final check reported graph version 15 and `closedEdgeIds: []` after reset. |
| Browser errors/network | The clean Playwright context reported 0 console errors and 0 warnings. Relevant API requests for health, graph, roads, buildings, places, routes, comparison, closure/reset, and all three corridor searches returned HTTP 200. |

## MapLibre rendering check

MapLibre MCP rendered the live app at 1280×720 after the visual changes. Reported camera: center [80.50634, 16.46456], zoom 14.8, bearing 28°, pitch 62°. The cyan Java route, OSM context, panels, and controls were present. No page-error or failed-request notice was returned by the render tool. The approved screenshots show a much denser, lower-angle city; the live render remains geographically accurate but visibly sparse around some route segments.

## Build, tests and data integrity

- mvn test — **34 tests passed; 0 failures, 0 errors, 0 skipped.**
- npm run build — **passed** (TypeScript check and Vite production build). Vite still warns that the minified JavaScript bundle is about 1.76 MB, over its 500 kB advisory threshold.
- All six core processed routing/map files match their recorded SHA-256 values: nodes.json, edges.json, roads.geojson, buildings.geojson, landuse.geojson, and places.geojson.
- The preserved 5 km visual-context baseline inventory validates **13/13** files. The 8 km context remains display-only and contains 51,332 OSM buildings and 8,829 OSM road ways; no routing inputs were changed.

## Captures

Desktop:

- [Explorer — Night Cyan, 1280×720](screenshots/dual-reference-final-explorer-night-1280x720.png)
- [Explorer — Ops Neon, 1280×720](screenshots/dual-reference-final-explorer-ops-1280x720.png)
- [Algorithm Arena — Night Cyan Java metrics, 1280×720](screenshots/dual-reference-final-arena-night-1280x720.png)
- [Algorithm Arena — Ops Neon, 1280×720](screenshots/dual-reference-final-arena-ops-1280x720.png)
- [Simulations — Night Cyan Java detour, 1280×720](screenshots/dual-reference-final-simulations-night-1280x720.png)
- [Simulations — Ops Neon Java detour, 1280×720](screenshots/dual-reference-final-simulations-ops-1280x720.png)
- [Places — Night Cyan, 250 m OSM results, 1280×720](screenshots/dual-reference-final-places-night-1280x720.png)
- [Places — Ops Neon, 250 m OSM results, 1280×720](screenshots/dual-reference-final-places-ops-1280x720.png)
- [Vehicle playback with follow camera](screenshots/dual-reference-final-vehicle-follow-desktop.png)

Mobile, 390×844:

- [Explorer — compact controls](screenshots/dual-reference-final-explorer-mobile-compact.png)
- [Algorithm Arena — Java metrics](screenshots/dual-reference-final-arena-mobile-results.png)
- [Simulations — real Java detour](screenshots/dual-reference-final-simulations-mobile.png)
- [Places — 250 m OSM results](screenshots/dual-reference-final-places-mobile-250m.png)
- [Places — expanded playback/panel overlap fixed](screenshots/dual-reference-mobile-overlap-fixed.png)
- [Overlap reproduction before the fix](screenshots/dual-reference-mobile-overlap-repro.png)

Ops Neon mobile captures are also available for Simulations and Places; the desktop set above includes all four application views in both themes.

The final desktop set above uses the route-fit camera at 1280×720. The Simulations captures show the real 1.9 km baseline and Java 3.4 km detour. After capture, closure reset was verified and the app was returned to Explorer / Night Cyan with an empty closure set.

## Files changed in this visual pass

- frontend/src/theme.ts — Night Cyan and Ops Neon map palette, extrusion contrast and atmosphere.
- frontend/src/map/map-view.ts — OSM road/building distance styling, road hierarchy, cyan route highlight, camera defaults, and mapped-edge closure marker.
- frontend/src/style.css — atmospheric and glass styling, route marker and closure label, and mobile HUD/panel overlap correction.
- docs/visual-reference-checklist.md — current dual-reference status and remaining limits.
- docs/dual-reference-visual-qa.md — this report.
- docs/screenshots/dual-reference-final-simulations-ops-1280x720.png — final 1280×720 Ops Neon simulation with active Java detour.

No Java, graph, core OSM dataset, routing API, or algorithm file was changed in the earlier visual pass. A later user-directed cleanup renamed the preview controller to `route-preview.ts`, removed its empty custom-WebGL wrapper and fake model state, and removed the unused Three.js packages while preserving the SVG arrow animation.
