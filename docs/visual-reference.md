# Visual Reference Plan

The four PNGs in `PATHFINDER_X_VISUAL_REFERENCES/` are the approved screen layouts. The two supplied 10-second videos provide transition and camera-motion references. The stills' values are examples only; the live application must display actual API values or an honest empty state.

## Shared frame and map composition

The references are 1536 × 864 desktop captures. A full-window MapLibre canvas dominates the frame, with a deep blue horizon and a high, tilted camera. The visual center is an S-bending cyan route running from the near foreground toward the upper center. Start and destination markers sit at the route ends. Real road/building/land-use/POI GeoJSON supplies every map feature; sparse OSM coverage must remain sparse rather than being filled with invented city blocks.

The shared overlay layout has a compact top bar with the Pathfinder X wordmark, four centered view tabs, an API-health badge and theme selector. A study-area chip sits below the brand. A narrow translucent control panel floats at the left edge; a compact result panel sits at the right edge. The lower-right map corner holds the compass dial and camera controls; OSM attribution remains visible. On narrow screens the side panels collapse into drawers so they cannot cover route selection.

## View plan

| View | Components and visual hierarchy | Source reference |
|---|---|---|
| Explorer — Night Cyan (default) | Top bar; area chip; left source/destination, algorithm and cost-mode controls; calculate button; closure/arena/places/layer entry points; right route summary; clean cyan route; route-distance chip; start/destination markers; compass and map controls. Metrics stay empty until Java returns a route. | `04-explorer-night-cyan.png` |
| Explorer — Ops Neon | Same Explorer components and geometry. Shift panel, building and road accents toward violet/magenta, with amber POI accents. Only show a second magenta path if the UI labels it as a Java-returned comparison/alternative. One POI entry point; heading is Route Operations/Summary. | `01-explorer-ops-neon.png` |
| Algorithm Arena | Shared shell and central map; left shared inputs and a `RUN BENCHMARK` action; right side-by-side Dijkstra/A* cards and a comparison chart built from actual backend measurements. Label the valid heuristic as Haversine lower bound when enabled. No fake playback, speed slider or placeholder results. | `03-algorithm-arena.png` |
| Simulations | Shared shell; left edge selection/details, closure confirmation and reset; center actual closed edge with red core and amber work-zone halo; cyan Java-recalculated route; right Original/Recalculated comparison using two actual route responses. No traffic overlay or peak-hour chart. | `02-road-closure-simulator.png` |
| Places | Shared Explorer shell; category filters and selected place details; amber dataset-backed markers, map layer toggles and optional Java corridor search. Show only names, categories and tags available in OSM. | Explorer design system from `04-explorer-night-cyan.png` |

## Video motion notes

- Video 1 fades from a dark navy field to the Explorer screen, cuts to the closure view, then returns to a wider route/city view before a Pathfinder X logo outro. Its route reveal and camera moves are useful; its garbled text and numeric claims are not.
- Video 2 moves across the 3D city, brings up the closure/work-zone scene, returns to Explorer/benchmark states, and uses a bright route reveal. Use restrained camera easing and a route reveal only after Java returns geometry. Keep the map and controls usable during transitions.
- Any route pulse, halo or reveal is cosmetic and follows the backend's geometry. Reduced-motion preferences disable orbit/pulses. No animation may imply a live vehicle, live traffic or a search event that Java did not return.

## Implementation constraints

- Camera baseline: pitch 58°, bearing −18°, zoom 15.4 where the data extent allows; fit routes without hiding them behind side panels.
- Use local MapLibre style layers and source-backed OSM roads/buildings/land use/places. Keep ordinary roads matte, without glow, and use a thin cyan Java route with only a subtle halo/highlight. No third-party basemap styling or API keys.
- Preserve glass panel opacity, fine blue/purple borders, small sans-serif labels and monospace metric values. Use icon-library icons for controls.
- Remove reference-only duplicate POI rows, fake operational metrics, unsupported traffic controls/charts, “Euclidean Heuristic” and generated watermark text.
- Daylight Clay is optional and lower priority than the required four views.

## Browser comparison, 11 November 2026

Playwright captures at 1280 × 720 are saved in `docs/screenshots/`: Night Cyan Explorer, Ops Neon Explorer, Algorithm Arena, Road Closure Simulator, Places, and the narrow Explorer check. MapLibre MCP also rendered the live Night Cyan page and validated the captured runtime style. The Explorer uses a 58° pitch and −18° bearing after route framing; both themes share one map and camera. Playwright verified actual route values, the Java benchmark, closure/reroute/reset, place filtering and details, map snapping, map layer visibility, zoom, compass reset, and the estimated-fastest route.

The implementation follows the shared frame, subdued palette, thin returned route, dark panels, top navigation, endpoint pins, compass, and screen-specific HUD hierarchy. Algorithm Arena places real Dijkstra/A* median cards and a measured-node comparison in the right HUD. Simulations shows the Java-closed edge and actual before/after route values. Places uses the shared Explorer shell and OSM-derived categories. By current user direction, the moving route indicator is an SVG arrow and there is no car model.

The closest faithful visual limit is the source geometry: the approved generated stills depict a dense cinematic city, while the real OSM study box has 609 footprints concentrated in only part of the viewport and six weakly connected graph components. The separate 8 km visual context has 51,332 OSM footprints, 8,829 road ways, and many open gaps; 50,820 building heights use the documented display-only fallback, and no `lane_markings=yes` ways are present. MapLibre extrudes available OSM polygons, but cannot reproduce a continuous skyline or street grid without invented geometry. PATHFINDER X keeps the data honest with a matte palette, subdued roads, a thin Java-returned route, blue-grey atmosphere, and dashboard HUD. The route follows imported edges, so its turns need not match the reference's S-shaped illustration. Per current user direction, no 3D vehicle model is included; the route preview remains an SVG arrow. No synthetic detour, traffic data, or additional POIs were added.

