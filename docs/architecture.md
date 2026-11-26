# PATHFINDER X Architecture

The browser renders the map and controls. Java is the authority for the imported road graph, snapping, routing, route metrics, comparisons, and runtime road closures. The frozen paths and JSON fields are in [`API-CONTRACT.md`](../API-CONTRACT.md).

## Data and request flow

```mermaid
flowchart LR
  OSM[Bounded OSM XML] --> P[Java OsmDataProcessor]
  P --> Files[nodes / edges / map GeoJSON / metadata]
  Files --> Load[DatasetBootstrap + GraphLoader]
  Load --> Graph[Graph + GraphManager]
  UI[Vite + TypeScript UI] -->|snap / route / compare / closure| API[Javalin REST API]
  API --> Services[Snap / Route / Comparison / Simulation services]
  Services --> Graph
  Graph -->|versioned responses| UI
  Files -->|roads / buildings / places| UI
  UI --> Map[MapLibre GL JS]
```

## Backend modules

- `src/main/java/com/pathfinderx/data/OsmDataProcessor.java` reads the saved OSM XML in Java, creates stable directed edge records and matching GeoJSON, validates the graph, and writes provenance metadata. `scripts/process-osm.bat` runs it reproducibly.
- `model/`, `graph/` implement immutable `Node`, `Edge`, `Graph`, loading/validation, the nearest-node spatial index, and `GraphManager` snapshots.
- `algorithm/` contains Java Dijkstra, A*, heuristic selection, path reconstruction, and measurements. The Haversine heuristic is enabled only if the imported graph passes the edge-length lower-bound check; otherwise A* uses a zero heuristic.
- `service/` contains route, snap, comparison, and closure logic. Each route or comparison captures one graph snapshot. Mutable closure state lives in `GraphManager`.
- `api/`, `dto/`, and `Main.java` expose the frozen Javalin contract and its shared error envelope. The server binds to `127.0.0.1:7070` and serves `frontend/dist` for the production-style local run.

## Frontend modules

- `frontend/src/api.ts` is the typed REST client. It sends map coordinates to Java for snapping and draws only returned route geometry.
- `frontend/src/main.ts` supplies the shared Explorer, Algorithm Arena, Simulations, and Places shell, theme selection, accessible controls, and screen-specific interactions.
- `frontend/src/map/map-view.ts` creates the MapLibre style and local GeoJSON layers, 3D building extrusions, a thin Java-route highlight, closure highlights, POI markers, pins, and camera controls. Ordinary roads do not glow.
- `frontend/src/map/route-preview.ts` interpolates a simulated route-following position and updates an inline SVG DOM marker plus follow camera. There is no 3D car model, model loader, or Three.js dependency; the current route preview is intentionally a navigation arrow.
- `frontend/src/theme.ts` defines Night Cyan (default), Ops Neon, and optional Daylight Clay tokens. `frontend/src/style.css` defines the glass panels, navigation, HUD, responsive layout, and map overlays.

## Runtime and local development

Use JDK 17+, Maven, Node.js and npm. The workspace was built with JDK 21, Maven 3.10.0, Node.js 24, Javalin 7.2.4, Vite 8.3.7, TypeScript 7.0.2, and MapLibre GL JS 6.17.0.

From the project root, `run-dev.bat` regenerates the OSM data and starts Java and Vite. To run separately, use `scripts/process-osm.bat`, `mvn compile exec:java`, then `cd frontend` and `npm run dev`. Vite proxies `/api` to port 7070. `run.bat` builds the frontend and serves it from Java.

## Data and visual limits

The app uses a project-selected OSM study box, not an official SRM campus boundary. The routing extract has 609 real footprints and six weakly connected road-graph components. A separate 8 km display-only context contains 51,332 buildings and 8,829 road ways, but density remains uneven and 50,820 context building heights use a deterministic display-only fallback. The reference stills depict a much denser city. Adding synthetic blocks or roads would misrepresent the source data, so the closest faithful implementation uses OSM footprints, roads, land use, and POIs with matte blue-grey buildings, subdued roads, a restrained Java route, and dashboard panels. By current user direction, the route preview remains an arrow and no 3D vehicle model is included. Fallback building heights and estimated road-class speeds are assumptions, not observed building measurements or traffic data.
