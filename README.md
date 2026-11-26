# PATHFINDER X

PATHFINDER X is a local road-network routing and visualization project built for a four-member Java team. The Java backend owns OSM graph construction, Dijkstra, A*, route costs, snapping, comparison metrics and runtime road closures. The Vite/TypeScript frontend displays only backend-returned paths and data.

The application also contains an isolated **Demo City** experience. It is served as the standalone document `frontend/public/demo-city/PATHFINDER_X_Urban_Intelligence_System_fixed.html` inside an iframe; its synthetic Aethelgard scene is separate from the real OSM map and Java routing workspace. **Real Map** is selected by default. Use the Real Map / Demo City selector in the header to switch experiences; switching hides and restores each workspace without reloading it.

The authoritative design and API requirements are [`PATHFINDER_X_FINAL_V3.md`](PATHFINDER_X_FINAL_V3.md). The four approved screen references are in [`PATHFINDER_X_VISUAL_REFERENCES/`](PATHFINDER_X_VISUAL_REFERENCES/). See [`docs/requirements-traceability.md`](docs/requirements-traceability.md) for the requirement-to-module map and phase status.

## Toolchain

- JDK 17 or newer
- Maven Wrapper downloads the pinned Maven 3.10.1 distribution (no global Maven install needed)
- Node.js 20.19+ or 22.12+ with npm

The code is written for Java 17 compatibility. The local workspace currently uses JDK 21 and Node.js 24.

## Development

Run `scripts/process-osm.bat` once to rebuild the processed graph and display files from the saved OSM XML. Then run `mvnw.cmd compile exec:java` for the Java API and, in a second terminal, `cd frontend; npm run dev`. The Vite server runs at `http://127.0.0.1:5173` and proxies `/api` to Javalin on `http://127.0.0.1:7070`. `run-dev.bat` runs the data processor and starts both services.

The production-style local run is `run.bat`, which builds `frontend/dist` and serves the frontend through Javalin at `http://127.0.0.1:7070`.

For a development run, start the backend with `mvnw.cmd compile exec:java` at the project root and start Vite with `cd frontend` followed by `npm run dev`. Open `http://127.0.0.1:5173`. The standalone Demo City file is available through the app at `/demo-city/PATHFINDER_X_Urban_Intelligence_System_fixed.html`; it is loaded on the first switch and retained for later switches.

## Verification and project guide

Run `mvnw.cmd test` from the root and `npm ci && npm run build` from `frontend`. Current architecture, dataset fields/assumptions, requirement traceability, reference comparison, dependency audit status and the 4–6 minute demo are in [`docs/`](docs/).

## Truthful data labels

OSM roads, buildings and places are source-backed. Assumed road-class speeds are estimates. Building height fallbacks are display-only. Closures are simulations. There is no live traffic, live vehicle tracking or predictive traffic data.

Attribution: © OpenStreetMap contributors. <https://www.openstreetmap.org/copyright>
