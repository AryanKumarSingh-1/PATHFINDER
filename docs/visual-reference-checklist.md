# PATHFINDER X visual-reference checklist

This checklist treats the supplied screenshots and the two supplied WhatsApp videos as visual evidence. The attached `Pasted text.txt` is the user's implementation directive; PATHFINDER_X_FINAL_V3.md remains the project's architecture and data-truth specification.

## Audited references

| Reference | Source | Required view/state |
|---|---|---|
| Explorer, Ops Neon | `C:/Users/Rachit.000/AppData/Local/Temp/codex-clipboard-aff7abc4-03b6-42bd-8e1f-1186e49d3d6f.jpg` | Desktop Explorer with purple/magenta treatment and route intelligence |
| Road Closure Simulator | `C:/Users/Rachit.000/AppData/Local/Temp/codex-clipboard-a2e08b39-9386-4fb3-b3fa-373c2283a4c1.jpg` | Desktop closure, obstruction, detour comparison |
| Algorithm Arena | `C:/Users/Rachit.000/AppData/Local/Temp/codex-clipboard-892bcceb-eb28-4f44-81ed-3c0f8dc21518.jpg` | Desktop Dijkstra/A* comparison |
| Explorer, Night Cyan | `C:/Users/Rachit.000/AppData/Local/Temp/codex-clipboard-ad490f48-d910-4bd0-bd73-f7ad0cb14113.jpg` | Desktop default Explorer |
| Mobile route preview | `C:/Users/Rachit.000/AppData/Local/Temp/codex-clipboard-101bebe4-4c63-440c-9d64-294293e49f77.jpg` | Vehicle on route, compass, route-progress HUD, realign and advance controls |
| Reference video 1 | `C:/Users/Rachit.000/Downloads/WhatsApp Video 2026-11-11 at 12.27.13 AM.mp4` | 854×480, 24 fps, 10 s; inspected via sampled contact sheet `docs/screenshots/visual-reference-video-audit-1.jpg` |
| Reference video 2 | `C:/Users/Rachit.000/Downloads/WhatsApp Video 2026-11-11 at 12.32.47 AM.mp4` | 1280×720, 24 fps, 10 s; inspected via sampled contact sheet `docs/screenshots/visual-reference-video-audit-2.jpg` |

## Visual and interaction requirements

| Area | Reference evidence | Implementation target | Existing location | Current status (17 Nov 2026 audit) |
|---|---|---|---|---|
| Composition | 1280×720 desktop; 60 px top band; floating glass panels at left/right; map fills remaining canvas | Keep shared full-screen map shell and same hierarchy across Explorer, Arena, Simulations, Places | `frontend/src/main.ts`, `frontend/src/style.css` | Present; some real-data density differences remain |
| City depth | Low camera angle, strong vanishing point, extruded buildings, visible skyline, dark navy/purple atmosphere | Preserve pitched MapLibre scene, real OSM context, controlled dusk/fog and distinct building forms | `frontend/src/map/map-view.ts`, `frontend/src/theme.ts` | Present; mapped buildings are uneven and do not form a continuous skyline |
| Roads | Clearly legible streets/intersections beneath brighter route | Retain source-backed routing and visual-context roads, emphasize road casing/core without glow | `frontend/src/map/map-view.ts` | Present; context is display-only; no OSM lane-marking ways exist |
| Primary route | Bright cyan route in the reference | Display only the Java-returned geometry with a clean thin line and subtle halo | `frontend/src/map/map-view.ts` | Present; 3.5 px core with low-opacity 7 px halo; actual route runs diagonally across this view |
| Closure route | Cyan active detour and amber/red simulated obstruction | Keep closure edges from GraphManager and the existing closure-only visual state | `frontend/src/main.ts`, `frontend/src/map/map-view.ts` | Present |
| Algorithm Arena | Distinct Dijkstra/A* cards and measured metrics | Keep Java comparison results and current screen treatment | `frontend/src/main.ts`, `frontend/src/style.css` | Present |
| Places | Shared Explorer shell, source-backed POIs, corridor radius visibly stated | Preserve Java-backed 100/250/500 m corridor search and data details | `frontend/src/main.ts`, `frontend/src/map/map-view.ts` | Present |
| Vehicle | Mobile reference shows a compact blue/white car aligned with the cyan road | Current user direction is to remove the 3D car model; keep the route preview indicator | `frontend/src/map/route-preview.ts` | No 3D model or loader is included; a 2D SVG arrow remains |
| Playback | Mobile frame shows route-progress and speed HUD; video shows cinematic camera transitions | Keep honest simulated play/pause/reset, rate, follow camera and progress controls | `frontend/src/main.ts`, `frontend/src/style.css`, `frontend/src/map/route-preview.ts` | Route-follow arrow, progress, controls and camera follow work |
| Responsive navigation | Mobile image uses compact HUD while vehicle remains the visual focus | Keep desktop shell intact; provide compact, touch-sized controls on narrow viewports | `frontend/src/style.css` | Compact drawer works; an expanded-panel/HUD overlap at 390 and 768 px was fixed and rechecked |
| Motion/accessibility | Route and camera movement are smooth; V3 requires reduced-motion support | Respect `prefers-reduced-motion`; motion remains cosmetic and uses only backend route coordinates | `frontend/src/map/route-preview.ts`, `frontend/src/style.css` | Simulated route motion uses Java-returned route geometry and honors reduced-motion mode |
| Truth and attribution | OSM attribution and no fake metrics/tracking | Keep OSM attribution, identify playback as simulated, preserve Java-generated route and metrics | `frontend/src/main.ts`, `PATHFINDER_X_FINAL_V3.md` | Present; attribution and simulated playback label are visible |

## Existing-project audit

- The app already uses Java 17+/Maven/Javalin and Vite/TypeScript/MapLibre GL JS 6.17.0.
- Java owns the routing graph, Dijkstra, A*, closures, snapping, comparison metrics, and OSM route-corridor POI search. This task changes no Java API or routing behavior.
- Map rendering uses local source-backed OSM route data plus separate visual-context assets. The current dataset has 318 nodes and 792 directed routing edges; the separate 8 km visual context includes real OSM features and does not enter the graph. The original 5 km context is preserved as a recoverable baseline.
- Explorer, Ops Neon, Algorithm Arena, Road Closure Simulator, Places, layer controls, route selection, route calculation, closure/reset, and corridor search are already implemented.
- The current camera is pitched and route-framed. Current captures are in `docs/screenshots/audit-current-*`; the older `final-explorer-night-cyan.png` is not a capture of the current style.
- Source inspection of `frontend/src/map/route-preview.ts` shows a MapLibre DOM `Marker` wrapping inline SVG. The empty custom-WebGL-layer wrapper and fake model readiness state have been removed; there is no vehicle model file.

## Vehicle implementation status

| Requirement | Current implementation | Current verification |
|---|---|---|
| 3D vehicle model | **Intentionally excluded by current user direction.** The route preview uses an SVG arrow. | No `.glb`, `.gltf`, `.bin` asset, Three.js dependency, or model loader exists in the frontend. |
| Route-follow arrow | Interpolates the Java response's route geometry and updates marker position/heading. | Playwright changed remaining route from 1.9 km to 1.8 km in 1.6 seconds at 4×; marker followed the active 11-edge Java route. |
| Playback controls | Start/pause, reset, 1×/2×/4×, progress and simulated-status HUD. | Playwright observed `READY` → `PLAYING`, advancing remaining distance, and returned the arrow to route start on reset. |
| Camera-follow mode | Optional follow toggle and realign; centers on the moving arrow and follows its heading. | Playwright observed camera zoom 17.5, pitch 62°, center following the moving route marker; bearing followed the route direction. |
| Route changes and screen transitions | New Java route resets arrow progress; preview remains attached across the shared map views. | Route, Arena, Simulations and Places requests succeeded; closure and reset recalculated the Java route. |
| Mobile preview layout | Compact responsive HUD and expandable left panel. | 390×844 and 768×1024 expanded panel bounds had no HUD overlap after the current CSS fix; no horizontal overflow. |
| Motion and truthfulness | Honors reduced-motion preference; UI identifies playback as simulated. | Current source and visible UI label confirm simulation; no traffic/live-position feed is implied. |

## Remaining visual differences

- The real 8 km OSM context expands the scene, but mapped density remains uneven beyond the campus and nearby settlements. No roads or buildings were fabricated to fill those gaps.
- The route-follow arrow is not a car. The current user direction is to keep the arrow and exclude the 3D model.
- Fresh Playwright load measured 4,840 ms to `map.loaded()` with 34,380,737 encoded bytes of visual-context GeoJSON and about 179.8 MB of JavaScript heap after a further second. This is not an apples-to-apples comparison with the historical 8 km runs; see [`dual-reference-visual-qa.md`](dual-reference-visual-qa.md).
- The current minified application chunk is 1.158 MB (315 kB gzip), and Vite emits its >500 kB advisory. Bundle splitting remains a performance improvement.

## Verification record

| Check | Evidence |
|---|---|
| Reference images inspected | All four supplied desktop images and the supplied mobile image listed above |
| Video frames inspected | Sampled contact sheets in `docs/screenshots/visual-reference-video-audit-1.jpg` and `docs/screenshots/visual-reference-video-audit-2.jpg` |
| Baseline implementation | `docs/screenshots/final-explorer-night-cyan.png` |
| API health before implementation | `GET http://127.0.0.1:7070/api/health` returned 200 with the dataset loaded (318 nodes, 792 directed edges) |
| Java tests | Fresh run could not start: `mvn` is unavailable and no Maven wrapper exists. Historical 12 Nov Surefire XML reports aggregate 34 tests, all passing. |
| Frontend production build | `npm run build` passed on 17 Nov after the mobile layout fix; Vite emitted the bundle-size warning above. |
| Playwright route and preview checks | Java `POST /api/route` and comparison/closure/corridor calls returned 200. Route-follow arrow advanced and follow camera moved; there is no GLB request/model to verify. |
| Playwright animation/control checks | Route advanced; play, braking pause, resume, playback-rate change, reset, camera-follow toggle and route-change reset all verified |
| Playwright responsive check | 390×844 mobile viewport had no document overflow; route preview controls fit within the viewport |
| MapLibre MCP visual validation | Current sanitized runtime style passes validation; `render_page` rendered the actual OSM map and Java route at 1280×720. |
| Current evidence captures | `docs/screenshots/audit-current-explorer-*`, `audit-current-arena-*`, `audit-current-simulations-*`, `audit-current-places-*`, and responsive captures listed in `dual-reference-visual-qa.md`. |

## 5 km versus 8 km OSM context validation (12 November 2026)

The unchanged core routing dataset is the only source for snapping, route results, closures, and metrics. The two visual contexts are display-only and use source OSM geometry and tags.

| Measurement | 5 km baseline | 8 km implementation |
|---|---:|---:|
| Building footprints | 19,127 | 51,332 |
| Context road ways | 3,933 | 8,829 |
| Land-use features | 271 | 511 |
| Crossing points | 14 | 14 |
| OSM-tagged lane-marking ways | 0 | 0 |
| Decoded visual-context GeoJSON transferred in browser | 13,353,704 bytes | 34,377,399 bytes |
| Map-ready time, Playwright desktop run | 1,978 ms | 2,848 ms |
| Largest GeoJSON resource duration | 155 ms | 272 ms |
| JavaScript heap after load | 128,208,500 bytes | 262,990,040 bytes |
| Visible source features in the tested camera viewport | 16,828 buildings / 4,142 roads | 32,467 buildings / 6,182 roads |

The browser timings are measured from the 1280×720 Playwright comparison run using the same Java route, camera, current-distance styling, and local development server. Heap readings use Chromium's `performance.memory` and are directional snapshots, not peak or total GPU memory. Asset resource durations are browser timing entries; the summed GeoJSON bytes are decoded body sizes. The 8 km scene adds real mapped context on the horizon and around the view, while the Java route remains prominent, but it does not form the continuous tall skyline seen in the generated reference.

The 8 km raw data was acquired through sixteen cached successful map tiles. Four larger parent requests returned HTTP 400 because each would exceed the OSM API's 50,000-node limit; all four were subdivided. A cache-only rerun made zero HTTP requests and reused all sixteen successful tiles. The final merged data contains 288,248 nodes, 62,373 ways, and 89 relations. There are no OSM lane-marked ways in the visual context; OSM-derived lane overlays therefore remain absent. Of 51,332 buildings, 50,820 heights use the documented deterministic display-only fallback because OSM height and levels tags are not present.

The capture comparison shows additional distant buildings and roads, with substantial sparse patches still visible. Since OSM density remains uneven and the 8 km assets require about 2.57× the decoded GeoJSON bytes of the 5 km baseline, no 10 km expansion is included or recommended from this milestone's evidence.

| Capture | Evidence |
|---|---|
| 5 km baseline, 1280×720 | [`context-5km-comparison-desktop.png`](screenshots/context-5km-comparison-desktop.png) |
| 8 km scene, same view | [`context-8km-comparison-desktop.png`](screenshots/context-8km-comparison-desktop.png) |
| 8 km vehicle preview, mobile | [`context-8km-vehicle-mobile.png`](screenshots/context-8km-vehicle-mobile.png) |

The core graph and dataset SHA-256 values remained unchanged during the 8 km generation. See [`osm-context-5km-vs-8km-report.md`](osm-context-5km-vs-8km-report.md) for full bounds, hashes, provenance, and the performance interpretation.

## Dual-reference integration update (12 November 2026)

The current implementation has been reviewed against `Tiny_3D_City_v2.html` for 3D visual language and `Pathfinder X – Live` for dashboard layout. The four Gemini desktop reference images and video contact sheets remain part of the comparison set. All four application views were captured at desktop and mobile sizes. Night Cyan and Ops Neon were exercised across the views.

Recent visual changes strengthen the blue/purple atmosphere, distance fade, OSM road hierarchy, building contrast, and cyan route highlight while keeping context layers separate from the routable graph. The closure warning is placed on the midpoint of a Java-closed OSM road. A mobile 390×844 overlap between expanded playback controls and an expanded panel was reproduced and fixed; the post-fix panels do not overlap, and the page has no overflow.

The earlier cinematic visual pass did not change Java, core OSM, graph, API, or route-calculation files. The later user-directed model cleanup renamed the arrow controller to `route-preview.ts` and removed unused Three.js dependencies; it left the Java route, corridor processing, and 8 km display context unchanged.

The scene is closer in palette, glass dashboard, route glow, and visual hierarchy. It still differs from the references in ways that real OSM coverage cannot resolve: buildings cluster in mapped areas rather than forming a continuous high-rise skyline; OSM supplies no lane-marking ways; and the actual Java route does not naturally lead toward the horizon like the reference art. No artificial geometry, fake windows, traffic, or route path was added. See [`dual-reference-visual-qa.md`](dual-reference-visual-qa.md) for measured interactions, test results, captures, and remaining limitations.

