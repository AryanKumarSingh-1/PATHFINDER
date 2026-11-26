# PATHFINDER X: Two Experience Integration QA

## Integration

- **Real Map** remains the default. Its existing MapLibre canvas, OSM data and Java API state stay mounted while hidden.
- **Demo City** is served as a separate static document in an iframe. The parent only switches visibility; the demo keeps its original Three.js renderer, controls, CSS and JavaScript.
- The Demo City frame is assigned its URL on the first switch and remains mounted on later switches. A visible `DEMO ENVIRONMENT · SYNTHETIC CITY` label distinguishes its procedural geography from OSM.
- Source: the supplied HTML attachment `a75d947b-d75b-462c-b99e-505c6459ab66`. The project copy at `frontend/public/demo-city/PATHFINDER_X_Urban_Intelligence_System_fixed.html` has SHA-256 `C02A13FBC81F9522E49FF2243673E72AEB28E555965D9DF0F8BE62643B6F43FC`, matching both the attachment and the production copy in `frontend/dist/demo-city/`.

## Verification (2026-11-18)

- `npm run build` — passed (`tsc --noEmit` and Vite production build).
- `mvnw.cmd test` — passed: 34 tests, 0 failures, 0 errors, 0 skipped.
- Playwright against Vite (`127.0.0.1:5173`) and the Javalin production static server (`127.0.0.1:7070`) confirmed Real Map is the launch state, Java Engine Connected, the MapLibre canvas is present, and the current Java route is 1.9 km.
- Production static request for `/demo-city/PATHFINDER_X_Urban_Intelligence_System_fixed.html` returned HTTP 200 and the expected standalone page title.
- Demo City loaded with its original page title, `THREE` present and an active WebGL context. The child page had zero scroll overflow at 1280×720, 1920×1080, 390×844 and 320×640 checks. The parent also had zero horizontal or vertical scroll overflow at those sizes; on mobile the location chip and experience switcher did not overlap.
- Switch testing preserved the same MapLibre canvas, selected route endpoints and route metrics. The same iframe `contentWindow` remained after switching back; no subsequent iframe load event or navigation occurred.
- A Java route recalculation succeeded. A real OSM closure produced a Java detour (1.9 km, graph v5 → 3.4 km, graph v6); resetting closures restored the 1.9 km route at graph v7. This reset left the runtime graph with no active closure.
- Demo City interaction smoke checks confirmed its Downtown camera preset changed the Three.js camera and Overview returned it to its starting position. Play made the demo vehicle visible and advanced it along the demo curve (progress 0.0089 → 0.0388; mesh position changed); Pause changed its state to `paused`.
- Keyboard testing reached the Real Map option with `Shift+Tab`; it exposed a 2 px `:focus-visible` outline and `Enter` activated the selection.
- Playwright reported no console errors. The demo HTML, Three.js scripts and font requests returned HTTP 200 in the browser session.
- One Playwright locator action hit the MCP's 5-second action timeout while the WebGL view was switching; the click had taken effect, and the following state check plus repeated desktop/mobile switching and interaction checks passed. This was an automation timeout, not a page console error.

## Captures

The screenshots are Playwright captures of the running app:

- [Demo City, 1280×720 (Vite)](../artifacts/pathfinder-demo-city-1280x720.png)
- [Demo City, 1920×1080 (Vite)](../artifacts/pathfinder-demo-city-1920x1080.png)
- [Demo City, 390×844 (Vite)](../artifacts/pathfinder-demo-city-390x844.png)
- [Real Map, 390×844 (Vite)](../artifacts/pathfinder-real-map-mobile-390x844.png)
- [Real Map, 1280×720 (production)](../artifacts/pathfinder-production-real-map-1280x720.png)
- [Demo City, 1280×720 (production)](../artifacts/pathfinder-production-demo-city-1280x720.png)
- [Demo City, 390×844 (production)](../artifacts/pathfinder-production-demo-city-390x844.png)

## Run instructions

Development:

1. In the project root, run `mvnw.cmd compile exec:java` to start the Java API on `http://127.0.0.1:7070`.
2. In `frontend`, run `npm run dev`.
3. Open `http://127.0.0.1:5173`; choose **Real Map** or **Demo City** in the header.

Production-style local run: run `run.bat` from the project root and open `http://127.0.0.1:7070`.

## Limitations

- Demo City intentionally retains its synthetic data and independent local JavaScript graph; it is not connected to the Java routing backend and is not an OSM representation.
- The supplied standalone HTML references Three.js and fonts from public CDNs. Those requests succeeded in this verification, but the demo's renderer and external fonts depend on network access when a browser has not cached them.
