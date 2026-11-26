# PATHFINDER X — FINAL V3
## Master Architecture, From-Scratch Build Specification, API Contract, Approved Visual References and Codex Implementation Guide

**Project:** PATHFINDER X — 3D Smart City Route Intelligence and Pathfinding Visualization System  
**Academic context:** 15-mark Java team project  
**Team size:** 4 members  
**Target build window:** 48 hours  
**Development environment:** Windows 11, VS Code, JDK 17+, Maven 3.9+, Node.js 20.19+ or 22.12+, npm, Codex  
**Initial geography:** A verified, small area around SRM University-AP and Neerukonda, Andhra Pradesh  
**Visual direction:** The four approved Gemini-generated desktop screen references bundled in `PATHFINDER_X_VISUAL_REFERENCES/`, with Night Cyan as the default theme and Ops Neon as an alternate theme  
**Backend authority:** Java owns the road graph, route computation, route costs, road closures, map-click snapping, route-corridor POI filtering and algorithm measurements. The browser visualizes backend results; it must not calculate routes.

**Build-from-scratch rule:** There is no pre-existing starter project or codebase. Create the complete project in a new, empty folder. This document is the specification Codex should follow. Do not assume that `pom.xml`, `package.json`, `README.md`, Java files, frontend files, data files or a Git repository already exist.

**Version note (10 November 2026):** Any technology stack is allowed by the course. Java remains responsible for all routing logic because this is the Java project being evaluated. The selected stack is Java 17 + Maven + Javalin 7, Vite + TypeScript + MapLibre GL JS, with deck.gl as an optional visual enhancement. This V3 retains the V2 from-scratch build, API and Maven corrections, and formally incorporates the four approved Gemini-generated screen references as the implementation visual baseline. It defines the four application views, removes misleading live-traffic concepts from the visual plan, and distinguishes illustrative screenshot metrics from real backend measurements. Library versions below are pinned starting points; keep the generated lockfiles and do not upgrade dependencies during the 48-hour build unless a verified compatibility or security issue requires it.

> **Truthfulness rule:** A polished interface is not evidence of real routing. Every route, cost, algorithm metric and closure response shown in the UI must come from the Java backend. Label synthetic data, assumed speed, fallback building height and simulation effects honestly. No claim of live traffic, live vehicle tracking, real-time navigation or AI prediction is in scope.

---

# PART 0 — V2 CHANGELOG AND FROZEN DECISIONS

| Area | Frozen V2 decision |
|---|---|
| Starting point | Build the entire application from an empty folder. No starter repository or existing project files are assumed. |
| Backend | Java 17+, Maven, Javalin 7.2.4, Jackson 2.23.0, JUnit Jupiter 6.1.3. |
| Frontend | Vite + TypeScript + MapLibre GL JS 6.17.0. deck.gl 9.4.1 is optional and uses `@deck.gl/maplibre` / `MapLibreOverlay`. |
| API | One frozen contract in Part I. Places are served only from `GET /api/map/places`; there is no `/api/places` route or alias. |
| Closure state | `edges.json` and `Edge` contain no `blocked` property. `GraphManager` alone owns the mutable `closedEdgeIds` set. |
| A* heuristic | `GraphValidator` verifies the edge-length lower-bound condition. Unsafe data must not silently use an invalid Haversine heuristic. |
| Maven run | `exec-maven-plugin` is configured with `com.pathfinderx.Main`; `mvn compile exec:java` is a supported command. |
| Static frontend | Vite proxy is used in development. In production, Javalin serves `frontend/dist` and the SPA entry point. |
| 3D buildings | Real OSM footprints are used where available. OSM height/levels are preferred; deterministic fallback extrusion is display-only. If footprints are absent, do not invent building geometry. |
| Road graph connectivity | Preserve valid directed roads and report components. Do not discard valid roads merely to force a strongly connected graph. |
| Scope | Java routing + API + map route display are the first end-to-end milestone. Higher-cost animation and advanced visual effects are deferred until the core works. |\n| Approved UI references | Four bundled screens: Explorer (Ops Neon), Road Closure Simulator, Algorithm Arena, and Explorer (Night Cyan). Night Cyan Explorer is the default. |\n| Visual truthfulness | Screenshot values are mock visual examples only. Replace every metric with Java API data; remove live traffic, peak-hour prediction and real vehicle tracking claims. |
| Branding and data | Use PATHFINDER X identity; show OpenStreetMap attribution when OSM data is used. Do not copy third-party branding or garbled screenshot text. |

---

# PART A — MASTER PROMPT FOR CODEX

Create a new, empty folder named `pathfinder-x`, open that folder in VS Code/Codex, and then give Codex the prompt in this part. There is no starter code to inspect. Codex must create the project structure and every initial file from scratch. After the first milestone, it must inspect the files it has created before making later changes.

## A1. Role and mission

You are the principal software architect, senior Java engineer, geospatial data engineer, frontend visualization engineer, QA engineer and technical mentor for PATHFINDER X.

Your mission is to create a complete, reliable, demonstrable, visually premium, locally data-driven 3D smart-city routing application from an empty folder within the 48-hour project window. No pre-existing repository, starter project, source file or data file is available. Create all of them.

Do not treat this as a generic map clone. The project must demonstrate:

1. A locally stored, real-world road graph extracted from OpenStreetMap for a limited area around SRM University-AP and Neerukonda.
2. Genuine Java implementations of Dijkstra and A*.
3. A 3D map with extruded buildings, road-network context, points of interest and glowing route overlays, styled to match the four approved Gemini-generated screen references bundled with this document (Part H).
4. A side-by-side algorithm comparison with truthful measured metrics.
5. A road-closure simulator that changes the Java graph and causes a new route to be calculated.
6. POI discovery around the route corridor.
7. Clean object-oriented Java design, modular code, test coverage, clear documentation and a repeatable demo.

## A2. Non-negotiable engineering rules

- Treat the opened project folder as empty. Do not claim to have inspected or preserved files that do not exist.
- First create the folder structure, `pom.xml`, frontend package configuration, configuration files, data schemas, README and initial tests described in this document.
- Build and test the first Java skeleton immediately after creating it. From that point onward, inspect the files created in previous milestones before editing them.
- Never generate the entire application in one unreviewed code dump. Implement the ordered milestones in Part K and keep the project runnable after each gate.
- Do not replace Java routing with Google Maps, Mapbox Directions, OSRM, GraphHopper, a JavaScript routing library or any external directions API.
- Do not fabricate road geometry, business names, traffic conditions, route metrics or algorithm results.
- Clearly label synthetic fixture data as **demo data**.
- Clearly label assumed road speeds and simulated congestion as **estimates/simulations**, never live traffic. The words "Live", "Traffic" and "Speed" must not appear in the UI unless real data backs them.
- Use the same node IDs and edge IDs consistently from data import through API response and frontend rendering.
- Keep a stable API contract. Coordinate schema changes before making them.
- Keep the project runnable after every milestone.
- Prefer a small correct feature over a large broken feature.
- No microservices, Kubernetes, authentication, cloud deployment, machine learning, nationwide map coverage or other unnecessary scope.
- Do not add a dependency without explaining why it is required.
- Never commit API keys, tokens or secrets. The design must work with **no API keys at all**.
- Validate all user-supplied IDs, algorithm names, route modes, coordinates and simulation requests.
- Do not allow a malformed request to crash the server.
- Do not silently swallow exceptions. Return useful error messages and log diagnostic details.
- Test algorithm correctness independently of the map UI.
- Benchmark algorithms on the same graph, source, destination, closure state and cost mode. Explain that individual run times are affected by JVM warm-up, machine load and graph size.
- A* must use an admissible heuristic for the selected cost metric (details in Part F6).
- Account for directed roads and one-way restrictions. For two-way roads, store two directed edges.
- Identify a closed road by a stable edge ID. If a road is bidirectional, close both directed counterparts only when the user explicitly chooses to close the physical road.
- Do not copy third-party branding (for example the Google Maps pin or wordmark seen in a reference screenshot). Use the PATHFINDER X identity.
- Respect OpenStreetMap attribution and the licensing/attribution requirements of any data, font, icon or tile provider used. Show "© OpenStreetMap contributors" in the UI.
- Do not copy the garbled text visible in the AI-generated reference screenshots. Reference screenshots are visual mood targets only.

## A3. Recommended technology stack (any stack allowed — this is the chosen one)

### Backend (Java — mandatory for routing)

- **Java 17 or newer** — core language and object-oriented architecture.
- **Maven 3.9 or newer** — build and dependency management.
- **Javalin 7.2.4** — lightweight HTTP server with routing and static-file hosting. Javalin 7 requires Java 17+ and defines routes inside the `Javalin.create(config -> { ... })` configuration block.
- **Jackson Databind 2.23.0** — JSON parsing and serialization.
- **JUnit Jupiter 6.1.3** — unit and integration tests (Java 17+).
- **`java.util.logging` or SLF4J-simple** — logging.

### Frontend

- **Vite + TypeScript** — fast dev server and typed code. Plain JavaScript is acceptable if the team prefers it.
- **MapLibre GL JS 6.17.0** — interactive map, camera tilt/rotation, fill-extrusion buildings, GeoJSON layers, markers, popups, optional sky/fog.
- **deck.gl 9.4.1 (optional; after MVP)** — use `@deck.gl/maplibre` and `MapLibreOverlay` for animated route pulses (`TripsLayer`) and optional effects. Do not use the older `@deck.gl/mapbox` / `MapboxOverlay` integration for this MapLibre project.
- **Three.js (optional)** — only for a single 3D vehicle model as a MapLibre custom layer. Skip if time is short; a glowing marker is acceptable.
- **CSS (hand-written, design tokens)** — glass panels, HUD cards, compass, legend. No heavy UI framework is needed.
- **Fonts** — one modern sans-serif (for example Inter or Manrope) and one monospace (for example JetBrains Mono or IBM Plex Mono), self-hosted via `@fontsource` packages to avoid external requests.
- **Icons** — Lucide or self-authored SVG (licence permitting).

### Geospatial data

- **OpenStreetMap** — source for roads, buildings and POIs.
- **Overpass Turbo / Overpass API** — bounded-area extraction.
- **OSMnx (Python preprocessing utility)** — offline cleaning and conversion to node/edge JSON. Python is a data-preparation utility only; the routing engine is Java. A pure-Java preprocessor is an acceptable alternative.
- **GeoJSON** — format for roads, buildings, POIs and routes.
- **PMTiles + tippecanoe (optional)** — package local vector tiles for fully offline map rendering.
- **SQLite (optional)** — only if persistence is needed; JSON files are enough for the MVP.

### Development and collaboration

- **VS Code**, **Git + GitHub**, **Codex**, **PowerShell**, **Postman / `.http` files / curl**.

### Why a web frontend and not JavaFX?

A full 3D geospatial renderer with glow, extrusion and animation is not a realistic two-day JavaFX task. A browser frontend delivers the screenshot-like look. If the course requires a desktop window, embed the built frontend in a JavaFX `WebView` or use a simple launcher script as a late packaging step.

---

# PART B — PRODUCT SCOPE AND USER EXPERIENCE

## B1. Product definition

PATHFINDER X is a local road-network intelligence and pathfinding visualization system. It lets a user explore a bounded 3D city area, choose two road intersections, calculate a route using Java algorithms, inspect algorithm behaviour, simulate road closures and discover nearby points of interest.

It is an educational routing prototype, not a production navigation service. It does not promise live traffic, turn-by-turn navigation, guaranteed real-world travel times or comprehensive business listings.

## B2. Main user journey

1. User opens the local application.
2. Frontend checks whether the Java API is healthy and shows a short loading view.
3. Frontend loads local graph metadata, road/building/POI GeoJSON from the backend.
4. Map renders the chosen local area with extruded buildings, glowing roads and POIs.
5. User picks a source and destination by **clicking the map** (Java snaps the click to the nearest graph node) or from a searchable list.
6. User chooses shortest-distance or estimated-fastest mode.
7. User chooses Dijkstra or A*.
8. Frontend sends a route request to Java.
9. Java validates the request and runs the selected algorithm on the local graph.
10. Java returns node sequence, edge sequence, route geometry, total distance, estimated time, explored-node count and execution duration.
11. Frontend draws the returned route with the glow style and updates metrics.
12. User can run the Algorithm Arena to compare both algorithms on the same input.
13. User can block a road edge (select from list or click the rendered road).
14. Java updates graph availability and recalculates the route; a notification card announces the simulated closure.
15. User can reset the road network.
16. User can filter POIs and inspect places near the route.
17. User can switch scene theme, reset the camera and start another scenario.

## B3. Screens and layout

### Main 3D City Explorer (references: screenshots 2, 3, 5)

- Full-height map as the main visual surface, default pitch 55–62°, bearing −20° to 35°.
- Top bar: product identity, local-engine status, selected area, scene theme switch and data attribution.
- Left rail: source, destination, routing mode, algorithm, simulation controls.
- Right rail: route distance, estimated duration, explored nodes, execution time, algorithm and route node list.
- Bottom legend: route, POI, blocked edge and graph node styles.
- Floating HUD: compass / north indicator, "route length remaining" card, zoom/pitch/reset controls.

### Algorithm Arena

- Dijkstra and A* results side by side.
- Both use exactly the same graph snapshot, source, destination and cost mode.
- Show route cost, explored nodes, execution time and path length; show graph version.
- Optional animated node expansion **only** if the backend returns real search-event records. Otherwise label the view "Route result comparison", never "live search playback".

### Road Closure Simulator (reference: screenshot 1)

- User selects an existing edge from a list or clicks a rendered road.
- Show edge ID, endpoints, road class and length.
- User confirms closure; backend marks the correct edge(s) unavailable.
- New route is requested and displayed. The closed segment is drawn red with a hatched/amber work-zone halo; a notification card reads "Simulated road closure".
- Reset restores original edge states.
- If no path remains the UI says "No route available with current closures". It never fakes an alternative.

### Places Intelligence

- Toggle POI visibility.
- Filter by restaurant, shop, hospital, fuel, education, hotel, ATM and other categories when present.
- Click a marker to show name, category and source/OSM ID if available.
- Route-corridor filter: show POIs within a configurable distance from route geometry; show the radius used.
- Do not imply that a POI is open, rated or verified unless that information exists in the dataset.

### Landing / loading state (reference: screenshot 4)

- Short loading view (isometric glowing-road backdrop, product name, one-line description) while health and data load.
- Clear error state if the Java engine is offline, with the command to start it.
- Must never delay the route demo.

## B4. MVP versus stretch features

### Core MVP — finish this before adding visual extras

1. Create and run the Java/Maven application from the empty folder.
2. Load a validated directed graph in Java.
3. Implement and test Dijkstra and A* for shortest distance.
4. Expose the frozen `/api/route` endpoint.
5. Render the Java-returned route on a MapLibre map.
6. Show source, destination, distance, selected algorithm and truthful route metrics.
7. Provide a repeatable demo with either a verified local OSM extract or a clearly labelled synthetic fixture.

### Demo-complete target — after the core MVP works

- 3D building extrusion from available OSM footprints; use the documented display-only height fallback.
- Side-by-side Dijkstra/A* comparison on the same graph snapshot.
- Road closure in Java and genuine rerouting.
- Dark Night Cyan visual system, glowing route, compass and glass HUD.
- Small, accurate POI dataset and markers when data is available.
- JUnit tests and a 4–6 minute demo script.

### Stretch only after the demo-complete target is stable

- Fastest estimated route using explicit tagged/assumed speed values.
- POIs within a route corridor (computed by Java).
- Flowing light pulses via deck.gl `TripsLayer`.
- Route-preview marker moving along returned geometry (cosmetic only).
- Search animation with actual backend search-event records.
- Click road on map to close it.
- Alternative routes, scenic preference and extra scene themes.
- Offline PMTiles, JavaFX WebView wrapper or SQLite persistence.

### Explicitly out of scope for 48 hours

- Live traffic feeds, real-time vehicle tracking or live navigation.
- Machine-learning traffic prediction or claims of AI route intelligence.
- Nationwide graph, Contraction Hierarchies or production routing service.
- Turn-by-turn voice navigation or real-time ETAs.
- User accounts, cloud sync, payments, bookings or deployment infrastructure.
- Full custom 3D city modelling or guaranteed building completeness.

### Explicitly out of scope for 48 hours

- Live traffic feeds.
- Real-time vehicle tracking.
- Machine-learning traffic prediction.
- Nationwide graph.
- Contraction hierarchies.
- Turn-by-turn voice navigation or "next turn" instructions.
- User accounts and cloud synchronization.
- Payment or booking systems.
- Full custom 3D city modelling.
- Production-grade route restrictions for every OSM access tag.

---

# PART C — ARCHITECTURE

## C1. High-level system architecture

```text
                              PATHFINDER X
                                   |
                +------------------+------------------+
                |                                     |
          WEB FRONTEND                           JAVA BACKEND
   Vite + TypeScript + CSS                    Java 17 + Maven + Javalin 7
                |                                     |
   MapLibre GL JS (3D map, layers)            HTTP REST API (JSON)
   deck.gl overlay (glow pulses)                      |
   HUD / glass panels / compass            Controllers + Validation
                |                                     |
        Fetch API / JSON  <------ HTTP ------>  Application Services
                                                      |
                                              GRAPH MANAGER (versioned state)
                                                      |
                                   +------------------+------------------+
                                   |                  |                  |
                                 Graph            Dijkstra              A*
                                   |                  |                  |
                                   +------------------+------------------+
                                                      |
                                              Route Result DTO -> JSON

 Local OSM data -> preprocessing -> nodes / edges / places / roads / buildings GeoJSON
                                              |
                                     Java local data loader
```

## C2. Layer responsibilities

### 1. Data layer
- Load local JSON data; validate schema and IDs; check node references, coordinate ranges, edge costs and speed values.
- Preserve OSM IDs and tags where practical.
- Keep the routing graph and display GeoJSON linked by stable IDs (`edgeId` property on every road feature).
- Expose clear dataset metadata (version, bounding box, retrieval date, counts, attribution).

### 2. Domain/model layer
- `Node`: intersection with ID, latitude, longitude, optional name.
- `Edge`: immutable directed road segment with ID, source, target, length, optional speed estimate, road class, direction-aware geometry and optional paired-edge ID. It has no `blocked` / `closed` property.
- `Graph`: node map and adjacency list.
- `Place`: point of interest with ID, name, category, coordinates and source tags.
- `RouteRequest`: validated source, destination, algorithm and cost mode.
- `RouteResult`: path nodes, path edges, route geometry, cost, distance, estimated duration, explored nodes and execution time.
- `AlgorithmMetrics`: explored nodes, settled nodes, relaxations, queue operations, elapsed time.
- `GraphSnapshot`: immutable, versioned view for consistent route comparisons.

### 3. Graph layer
- `GraphLoader`, `GraphValidator`, `GraphBuilder`, `GraphManager` (owns current state and closures), optional `GraphRepository`.
- `SpatialIndex`: uniform grid over node coordinates for fast nearest-node snapping.

### 4. Algorithm layer
- `RoutingAlgorithm` interface; `DijkstraAlgorithm`; `AStarAlgorithm`; `Heuristic`; `PathReconstructor`; `AlgorithmMetrics`.

### 5. Service layer
- `RouteService`, `RouteComparisonService`, `SimulationService`, `PlacesService`, `GraphService`, `SnapService`.

### 6. API layer
- `ApiServer`, `RouteController`, `GraphController`, `PlacesController`, `SimulationController`, `ApiExceptionHandler`.

### 7. Frontend layer (TypeScript modules)
- `main.ts` (startup, app state), `api.ts` (all backend calls), `map/style.ts` (dark style JSON and theme tokens), `map/layers.ts` (sources and layers), `map/route-layer.ts` (route glow + deck.gl pulses), `map/markers.ts`, `map/camera.ts`, `ui/panels.ts`, `ui/hud.ts` (compass, metric card, notification), `features/route.ts`, `features/arena.ts`, `features/places.ts`, `features/simulation.ts`, `theme.ts`.

---

# PART D — PROJECT STRUCTURE (CREATE FROM SCRATCH)

Create one new project folder from scratch. It contains a Maven Java backend and a Vite frontend. During development, run them as separate local processes and proxy `/api` from Vite to Javalin. In production/demo mode, build the frontend into `frontend/dist` and let Javalin serve those files. Do not expect this folder or any of its files to exist before the bootstrap steps in Part J.

```text
pathfinder-x/
├── README.md
├── PATHFINDER_X_FINAL_V2.md            (copy this specification into the project root)
├── TEAM-TASKS.md
├── API-CONTRACT.md
├── pom.xml
├── .gitignore
├── run.bat                            (build + start, Windows)
├── run-dev.bat                        (backend + Vite dev server)
├── data/
│   ├── raw/README.md
│   ├── processed/
│   │   ├── nodes.json
│   │   ├── edges.json
│   │   ├── places.json
│   │   ├── roads.geojson              (every feature has edgeId / physicalRoadId)
│   │   ├── buildings.geojson          (height, levels, heightSource)
│   │   ├── places.geojson
│   │   └── dataset-metadata.json
│   └── fixtures/
│       ├── test-nodes.json
│       └── test-edges.json
├── scripts/
│   ├── README.md
│   └── preprocess_osm.py
├── src/
│   ├── main/
│   │   ├── java/com/pathfinderx/
│   │   │   ├── Main.java
│   │   │   ├── config/
│   │   │   ├── api/
│   │   │   ├── dto/
│   │   │   ├── model/
│   │   │   ├── data/
│   │   │   ├── graph/
│   │   │   ├── algorithm/
│   │   │   ├── service/
│   │   │   └── util/
│   │   └── resources/application.properties
│   └── test/java/com/pathfinderx/{graph,algorithm,service,api}/
├── frontend/
│   ├── package.json
│   ├── vite.config.ts
│   ├── tsconfig.json
│   ├── index.html
│   ├── public/
│   │   ├── fonts/                     (self-hosted, optional)
│   │   └── tiles/                     (optional local .pmtiles)
│   └── src/
│       ├── main.ts
│       ├── api.ts
│       ├── theme.ts
│       ├── styles/{tokens.css,layout.css,components.css,hud.css,responsive.css}
│       ├── map/{style.ts,layers.ts,route-layer.ts,markers.ts,camera.ts}
│       ├── ui/{panels.ts,hud.ts,notifications.ts}
│       └── features/{route.ts,arena.ts,places.ts,simulation.ts}
└── docs/
    ├── architecture.md
    ├── data-dictionary.md
    ├── demo-script.md
    ├── viva-preparation.md
    └── visual-reference.md            (screenshots + mapping to scenes)
```

Do not create empty classes for every possible future feature. Add modules when the corresponding implementation begins. Keep the structure understandable to a student evaluator.

---

# PART E — GEOSPATIAL DATA WORKFLOW

## E1. Define the geographical boundary first

Do not begin by downloading an entire district or state.

1. Open OpenStreetMap and locate SRM University-AP, Neerukonda.
2. Define a small bounding box around the campus and nearby connecting roads (a few kilometres across is plenty).
3. Include enough road network to create several alternative paths and at least one loop for closure rerouting.
4. Keep the first extract small enough to preprocess in minutes.
5. Record the bounding box and extraction date in `dataset-metadata.json`.
6. Preserve OpenStreetMap attribution in the UI and report.

The exact bounding box must be chosen from the visible map and verified. Do not guess coordinates and claim they are an official campus boundary.

## E2. Acquire the data

Use Overpass Turbo / Overpass API (bounded `bbox`) or a suitable OSM extract.

Collect:

- Drivable roads: `highway=*` with access restrictions considered.
- Road attributes: `highway`, `name`, `oneway`, `maxspeed`, `surface`, `access`, `lanes` where present.
- Buildings: `building=*`, plus `height`, `building:levels`, `min_height` where present.
- Places: `amenity=*`, `shop=*`, `tourism=*`, `leisure=*`, `office=*`.
- Landmarks and campus features (`landuse`, `leisure=park`, water) for ground-colour context in the map style.

Do not assume every `highway` feature is a public drivable road. Exclude footways, cycleways, paths, steps and restricted access classes unless the project explicitly supports them.

## E3. Convert road geometry into a graph

A road polyline is not yet a routing graph. Preprocessing must:

1. Read OSM road geometries.
2. Identify intersections and split ways at graph nodes (OSMnx `simplify=True` keeps geometry on edges).
3. Create stable node IDs (OSM node IDs where available).
4. Create directed edge records with stable IDs.
5. Respect one-way tags (`oneway=yes/-1`, roundabouts).
6. Create reverse directed edges for two-way segments and store `pairedEdgeId`.
7. Calculate segment length in metres using geodesic distance or a reliable geometry-length method.
8. Preserve segment geometry for map display (`[lon, lat]` arrays).
9. Store speed values only when supplied or explicitly estimated by road class; set `speedSource` to `tagged` or `assumed`.
10. Analyse weakly connected components and directed reachability. Preserve valid roads by default; do not discard valid roads merely to force the graph into one strongly connected component. If the selected demo area has disconnected components, record their sizes and choose test endpoints from a connected component.
11. Export graph JSON and GeoJSON with the **same IDs**.
12. Record provenance and assumptions.

## E4. Building export rules (for the 3D look)

`buildings.geojson` properties:

- `id` — OSM way/relation ID.
- `height` — metres used for rendering.
- `heightSource` — one of `osm-height`, `osm-levels`, `fallback`.
- `minHeight` — metres (0 if absent).

Height policy:

1. If `height` tag parses, use it.
2. Else if `building:levels` exists, use `levels × 3.2` m.
3. Else use a deterministic **display-only fallback** between 8 and 18 m derived from a hash of the OSM ID, and mark `heightSource = "fallback"`.

Document the fallback in the UI legend ("Building heights partly estimated for display"). Never claim fallback heights are real.

## E5. Recommended JSON schemas

### nodes.json

```json
[
  { "id": "osm-node-or-stable-id", "lat": 16.0, "lon": 80.0, "name": "Optional intersection label" }
]
```

### edges.json

```json
[
  {
    "id": "edge-stable-id",
    "from": "node-a",
    "to": "node-b",
    "distanceMeters": 125.5,
    "speedKph": 25.0,
    "speedSource": "assumed",
    "roadType": "residential",
    "name": "Optional road name",
    "oneway": true,
    "pairedEdgeId": "edge-reverse-id-or-null",
    "physicalRoadId": "road-group-id",
    "geometry": [[80.0, 16.0], [80.001, 16.001]],
    "osmWayId": "optional-source-id"
  }
]
```

`blocked` is not a valid field and must not appear in `edges.json`. Closure state lives only in `GraphManager` and is never persisted in the static graph files.

Coordinates in GeoJSON-style arrays are `[longitude, latitude]`, not `[latitude, longitude]`.

### places.json

```json
[
  { "id": "osm-element-id", "name": "Place name from OSM", "category": "restaurant", "lat": 16.0, "lon": 80.0, "tags": { "amenity": "restaurant" } }
]
```

### dataset-metadata.json

Include: dataset name, data source, retrieval date, bounding box, OSM attribution, counts (nodes, directed edges, buildings, POIs), preprocessing tool and version, known limitations, whether speed values are observed/tagged/assumed, and the building-height policy.

## E6. Data quality gates

Do not use the real dataset until these checks pass:

- Every edge's `from` and `to` IDs exist.
- Every edge has positive distance.
- **Every edge's `distanceMeters` ≥ Haversine distance between its endpoint nodes (within 0.5 m tolerance) to enable the Haversine heuristic. If this check fails, use `h = 0` and report `heuristicMode = "ZERO_FALLBACK"`; never use an unsafe Haversine estimate.
- Coordinates are within valid latitude/longitude ranges.
- No duplicate stable IDs.
- One-way restrictions are preserved.
- No accidental disconnected components caused by preprocessing errors.
- At least one known reachable source/destination pair, and at least one pair with two distinct alternative routes (for the closure demo).
- Route geometry follows the associated road segment geometry.
- POIs and buildings are inside or near the selected project area.
- The graph and GeoJSON refer to the same node/edge IDs.
- All data is clearly attributed.

If real data processing fails under the deadline, use the small labelled synthetic fixture to demonstrate algorithms and clearly state that real OSM integration is pending. Never misrepresent the fixture as actual roads.

---

# PART F — GRAPH AND ROUTING ENGINE DESIGN

## F1. Graph representation

```java
Map<String, List<Edge>> adjacency;
Map<String, Node> nodes;
Map<String, Edge> edgesById;
```

Adjacency lists suit sparse road networks; `HashMap` gives fast lookup; `ArrayList` stores outgoing edges; `PriorityQueue` supports frontier selection.

## F2. Node model

`String id`, `double latitude`, `double longitude`, `String name` (optional). Immutable.

## F3. Edge model

`String id`, `String fromNodeId`, `String toNodeId`, `double distanceMeters`, `double speedKph`, `String speedSource`, `String roadType`, `String name`, `String pairedEdgeId`, `String physicalRoadId`, `List<Coordinate> geometry`, `String osmWayId`. Immutable.

Closure state is **not** a field on `Edge` or any static data file. `GraphManager` alone holds a `Set<String> closedEdgeIds` and builds immutable, versioned snapshots. A reset clears that runtime set.

## F4. Routing cost modes

**Shortest distance:** edge cost = `distanceMeters`. Route cost is in metres.

**Estimated fastest:** `timeSeconds(e) = distanceMeters(e) / (speedKph(e) × 1000 / 3600)`. Route cost is in seconds. Label as estimated time; never live traffic. If no reliable speed exists, disable fastest mode or use documented default speeds by road class and label them assumptions.

## F5. Dijkstra

1. Validate source and destination.
2. Initialize distance to infinity; source = 0.
3. Push source into a `PriorityQueue` ordered by tentative cost.
4. Pop the smallest entry; skip stale entries.
5. If the destination is settled, stop.
6. For each outgoing non-closed edge, compute candidate cost; if lower, update distance and predecessor edge, then push.
7. If unreachable, return a controlled `NO_ROUTE` error.
8. Reconstruct node and edge sequences.
9. Compute route geometry, physical distance and estimated time.
10. Record elapsed time and explored nodes.

Complexity with a binary heap: `O((V + E) log V)`.

## F6. A*

Priority is `f(n) = g(n) + h(n)`.

- First run the graph's heuristic-safety validation. If every edge length is at least the Haversine distance between its endpoint nodes (within 0.5 m tolerance), the Haversine lower bound is available. If this condition fails, use `h = 0` and set `heuristicMode = "ZERO_FALLBACK"`; correctness is preserved, but A* has no heuristic advantage and behaves like Dijkstra.
- Shortest-distance mode: when validation passes, `h(n) = Haversine(n, goal)`.
- Estimated-fastest mode: when validation passes and every traversable edge has a valid speed, `h(n) = Haversine(n, goal) / maxSpeedMps`, where `maxSpeedMps` is the maximum speed over all traversable edges in the graph snapshot. If speed data is incomplete, reject fastest mode with `FASTEST_MODE_UNAVAILABLE`; do not invent a max-speed bound.
- Skip stale entries; stop when the destination is popped; relax non-closed edges only.
- Do not claim A* is always faster than Dijkstra; it may explore fewer nodes but runtime varies.

## F7. Route result

Return at minimum: algorithm, mode, ordered node IDs, ordered edge IDs, GeoJSON LineString, total physical distance in metres, estimated duration in seconds (if supported), cost with unit, explored node count, `executionTimeNanos`, dataset identifier and graph version. Include `heuristicMode` (`HAVERSINE`, `ZERO_FALLBACK` or `null`). The UI may convert nanoseconds to milliseconds for display. Keep `cost`, `distanceMeters` and `estimatedSeconds` distinct.

## F8. Benchmark fairness

Same snapshot, source, destination, mode and closure state; same JVM; warm up; repeat and report the median; check both algorithms agree on optimal cost; show explored nodes and time separately; explain that tiny graphs show negligible differences.

## F9. Nearest-node snapping (Java)

Clicking the map must not compute anything in JavaScript beyond sending `{lat, lon}`. `SnapService` uses a uniform-grid `SpatialIndex` to return the nearest node (and distance in metres) with a maximum snap distance (for example 150 m); otherwise it returns a `NO_NEARBY_NODE` error.

---

# PART G — ROAD CLOSURE AND SIMULATION

## G1. Stable edge identity

Every edge needs a stable ID. Never identify roads by display coordinates or array index. The rendered road feature carries `edgeId` and `physicalRoadId`.

## G2. Closure workflow

1. Frontend loads roads GeoJSON with `edgeId` properties.
2. User selects an edge (list or click via `queryRenderedFeatures`).
3. Frontend shows endpoints and road information via `GET /api/graph/edges/{edgeId}`.
4. User confirms closure.
5. Frontend sends `POST /api/simulation/closures`.
6. Backend validates the edge ID.
7. `SimulationService` marks the edge closed; with `closePairedDirection=true` it also closes `pairedEdgeId`.
8. Backend increments graph version.
9. Frontend requests a new route.
10. New route avoids closed edges.
11. Map highlights the closed road in red with a work-zone halo; replacement route is cyan; a notification card appears.
12. Reset restores the initial state and increments graph version.

## G3. Concurrency and snapshot safety

- Synchronize graph state mutations.
- Route calculations run on an immutable `GraphSnapshot`.
- Comparison runs both algorithms on one snapshot.
- Include `graphVersion` in every response.
- Never change edge state halfway through a run.

## G4. Simulation labels

Use "Simulated road closure", "Estimated travel time", "Demo traffic penalty". Never use "live traffic" unless an actual live source is connected and verified.

---

# PART H — VISUAL REPLICATION SPECIFICATION (MAP + UI THAT MATCHES THE SCREENSHOTS)

This part is the implementation specification for the four approved Gemini-generated desktop screen references bundled beside this Markdown file. These four screenshots are the approved visual baseline for layout, hierarchy, color, HUD placement and screen-specific controls. A WebGL map cannot be pixel-identical to a rendered 3D film still, but the techniques below reproduce the same look: dark digital-twin city, extruded buildings, glowing roads, bright cyan route, floating glass HUD, compass, pins and a closure notification.

## H1. Approved reference screenshot → application view mapping

The four bundled Gemini-generated screenshots are the authoritative application references. Earlier exploratory images may still inform atmosphere and effects, but they do not override these four approved layouts.

| Reference | Screenshot file | Approved view/theme | Implementation direction |
|---|---|---|---|
| 1 | `01-explorer-ops-neon.png` | Explorer — **Ops Neon** (alternate) | Keep the Explorer layout and controls; use restrained magenta/violet/amber accents. Remove the duplicate POI row and change `REAL-TIME OPERATIONS` to `ROUTE OPERATIONS`. |
| 2 | `02-road-closure-simulator.png` | **Simulations** | Show a genuine closed edge, amber work-zone treatment, Java-calculated cyan detour and original/recalculated route comparison. Remove unsupported traffic overlay and peak-hour delay chart. |
| 3 | `03-algorithm-arena.png` | **Algorithm Arena** | Show side-by-side Dijkstra/A* results from the same graph snapshot. All metrics and any search playback must come from Java. |
| 4 | `04-explorer-night-cyan.png` | Explorer — **Night Cyan** (default) | This is the default landing view: large 3D map, cyan route, compact left controls, right route summary, top navigation and compass. |

**Default theme is Night Cyan.** Ops Neon is an alternate palette applied to the same Explorer component system. Daylight Clay remains optional/stretch and must not delay the MVP. The Places view uses the shared Explorer shell and is specified in H13.

## H2. Scene theme tokens

```ts
// theme.ts
export type Theme = {
  name: 'night-cyan' | 'ops-neon' | 'daylight-clay';
  ground: string; landuse: string; water: string;
  buildingLow: string; buildingHigh: string; buildingOpacity: number;
  roadCasing: string; roadCore: string; roadGlow: string; roadGlowOpacity: number;
  route: string; routeGlow: string; routeAlt: string;
  poi: string; closed: string; workZone: string; vehicle: string;
  panelBg: string; panelBorder: string; text: string; textDim: string;
  skyTop: string; skyHorizon: string; fog: string;
  light: { color: string; intensity: number; position: [number, number, number] };
};

export const NIGHT_CYAN: Theme = {
  name: 'night-cyan',
  ground: '#060c1b', landuse: '#0f3a2e', water: '#0a2a52',
  buildingLow: '#16233f', buildingHigh: '#3a5384', buildingOpacity: 0.94,
  roadCasing: '#0b1630', roadCore: '#27406e', roadGlow: '#1f6bff', roadGlowOpacity: 0.35,
  route: '#22e4ff', routeGlow: '#00b7ff', routeAlt: '#8a7bff',
  poi: '#ffb02e', closed: '#ff3b4e', workZone: '#ffb81c', vehicle: '#e8f4ff',
  panelBg: 'rgba(10,18,40,0.62)', panelBorder: 'rgba(120,170,255,0.25)',
  text: '#eaf2ff', textDim: '#8ea3c7',
  skyTop: '#0a1030', skyHorizon: '#7a4f8f', fog: '#1a2250',
  light: { color: '#7fb2ff', intensity: 0.4, position: [1.5, 200, 35] },
};

export const OPS_NEON: Theme = {
  ...NIGHT_CYAN, name: 'ops-neon',
  ground: '#050816', landuse: '#1a1050', water: '#0b1a55',
  buildingLow: '#0f1536', buildingHigh: '#3a1f86',
  roadCasing: '#120a33', roadCore: '#3b1d7a', roadGlow: '#ff2fa0', roadGlowOpacity: 0.55,
  route: '#ff3fb0', routeGlow: '#ff7a1a', routeAlt: '#7a4dff',
  poi: '#ff7a1a', panelBg: 'rgba(14,10,40,0.66)', panelBorder: 'rgba(255,80,190,0.30)',
  skyHorizon: '#c2307f', fog: '#1b0f4a',
  light: { color: '#c58bff', intensity: 0.45, position: [1.5, 215, 30] },
};

export const DAYLIGHT_CLAY: Theme = {
  name: 'daylight-clay',
  ground: '#e9f0fb', landuse: '#d8ead9', water: '#bcd7f2',
  buildingLow: '#dfe8f6', buildingHigh: '#ffffff', buildingOpacity: 1.0,
  roadCasing: '#cfdbee', roadCore: '#f7faff', roadGlow: '#9cc3ff', roadGlowOpacity: 0.25,
  route: '#17d0ee', routeGlow: '#5ee7ff', routeAlt: '#8a6fe8',
  poi: '#ff9d1c', closed: '#ff9d1c', workZone: '#ffbf1f', vehicle: '#8a6fe8',
  panelBg: 'rgba(255,255,255,0.72)', panelBorder: 'rgba(60,110,170,0.25)',
  text: '#10315a', textDim: '#4d6a8f',
  skyTop: '#cfe3ff', skyHorizon: '#f2f7ff', fog: '#e9f0fb',
  light: { color: '#ffffff', intensity: 0.55, position: [1.2, 135, 55] },
};
```

Exact hex values are starting points; tune by eye against the approved screen references in the browser.

## H3. Basemap strategy (no API key, no branded style)

Build the style **in code** so the map never depends on a third-party style or key and no text labels need external glyph files:

```ts
// map/style.ts
import type { StyleSpecification } from 'maplibre-gl';
import type { Theme } from '../theme';

export function buildStyle(t: Theme): StyleSpecification {
  return {
    version: 8,
    sources: {},                       // data sources are added on 'load'
    layers: [{ id: 'bg', type: 'background', paint: { 'background-color': t.ground } }],
  } as StyleSpecification;
}
```

Rules:

- Do **not** use text/symbol layers in the map (no glyph server needed). Labels such as the distance chip and place names are HTML markers/popups.
- All road, building, landuse and POI geometry comes from local `data/processed` files served by Java. With a self-authored local style, the application does not need a third-party tile server or API key. It can run offline after dependencies and data have been installed/built.
- Optional upgrade: package vector tiles as **PMTiles** (tippecanoe) and add the `pmtiles` protocol for a fully offline contextual basemap (water, landuse, wider roads outside the routing box).
- Optional upgrade: use a free public vector style only as a *context layer* beneath the local layers; keep attribution. The default does not need this.

## H4. Layer stack (bottom → top)

1. `bg` — background ground colour.
2. `landuse` — fill, muted green/teal patches (parks, campus green) from optional `landuse.geojson`. Gives the green terrain patch seen in screenshot 2.
3. `roads-casing` — dark wide line under roads.
4. `roads-glow` — blurred bright line (screenshot 4's glowing outlines).
5. `roads-core` — crisp road centre line, width by zoom and `roadType`.
6. `buildings-3d` — `fill-extrusion`.
7. `closed-halo` — amber wide dashed line + hatched/translucent polygon on closed edges.
8. `closed-core` — red line on closed edges.
9. `route-glow-wide`, `route-glow`, `route-core` — the hero route.
10. deck.gl `TripsLayer` — flowing light pulses on top of the route (interleaved).
11. HTML markers — start, destination, POIs, cones, route-preview vehicle, distance chip.

Layer code:

```ts
// map/layers.ts (excerpt)
export function addCityLayers(map: maplibregl.Map, t: Theme) {
  map.addSource('roads', { type: 'geojson', data: '/api/map/roads' });
  map.addSource('buildings', { type: 'geojson', data: '/api/map/buildings' });
  map.addSource('places', { type: 'geojson', data: '/api/map/places' });
  map.addSource('route', { type: 'geojson', data: emptyFC() });
  map.addSource('closed', { type: 'geojson', data: emptyFC() });

  const widthByZoom = (a: number, b: number): any =>
    ['interpolate', ['linear'], ['zoom'], 13, a, 18, b];

  map.addLayer({ id: 'roads-casing', type: 'line', source: 'roads',
    layout: { 'line-cap': 'round', 'line-join': 'round' },
    paint: { 'line-color': t.roadCasing, 'line-width': widthByZoom(3, 16) } });

  map.addLayer({ id: 'roads-glow', type: 'line', source: 'roads',
    layout: { 'line-cap': 'round', 'line-join': 'round' },
    paint: { 'line-color': t.roadGlow, 'line-opacity': t.roadGlowOpacity,
             'line-width': widthByZoom(4, 22), 'line-blur': 8 } });

  map.addLayer({ id: 'roads-core', type: 'line', source: 'roads',
    layout: { 'line-cap': 'round', 'line-join': 'round' },
    paint: { 'line-color': t.roadCore, 'line-width': widthByZoom(1.5, 9) } });

  map.addLayer({ id: 'buildings-3d', type: 'fill-extrusion', source: 'buildings',
    paint: {
      'fill-extrusion-color': ['interpolate', ['linear'], ['get', 'height'],
                               5, t.buildingLow, 40, t.buildingHigh],
      'fill-extrusion-height': ['get', 'height'],
      'fill-extrusion-base': ['coalesce', ['get', 'minHeight'], 0],
      'fill-extrusion-opacity': t.buildingOpacity,
      'fill-extrusion-vertical-gradient': true,
    } });

  map.addLayer({ id: 'closed-halo', type: 'line', source: 'closed',
    paint: { 'line-color': t.workZone, 'line-width': 18, 'line-opacity': 0.55,
             'line-blur': 3, 'line-dasharray': [1.2, 1.2] } });
  map.addLayer({ id: 'closed-core', type: 'line', source: 'closed',
    paint: { 'line-color': t.closed, 'line-width': 5 } });

  map.addLayer({ id: 'route-glow-wide', type: 'line', source: 'route',
    layout: { 'line-cap': 'round', 'line-join': 'round' },
    paint: { 'line-color': t.routeGlow, 'line-width': 26, 'line-opacity': 0.22, 'line-blur': 14 } });
  map.addLayer({ id: 'route-glow', type: 'line', source: 'route',
    layout: { 'line-cap': 'round', 'line-join': 'round' },
    paint: { 'line-color': t.routeGlow, 'line-width': 12, 'line-opacity': 0.55, 'line-blur': 5 } });
  map.addLayer({ id: 'route-core', type: 'line', source: 'route',
    layout: { 'line-cap': 'round', 'line-join': 'round' },
    paint: { 'line-color': t.route, 'line-width': 5 } });
}
```

Notes:

- Road width must read as a *road* at street zoom; the route must be visibly wider than any road.
- Use `['match', ['get','roadType'], ...]` to make primary/secondary roads slightly wider than residential.
- Keep `buildings-3d` below the route layers; if the extrusions hide the route at high pitch, raise route width or add a thin white casing line under the core.
- Use `fill-extrusion-vertical-gradient` for the lighter-top, darker-base shading seen in the approved screen references.

## H5. Lighting, sky, fog and camera

```ts
map.setLight({ anchor: 'viewport', color: t.light.color,
               intensity: t.light.intensity, position: t.light.position });

// Verify the sky/horizon properties against the pinned MapLibre GL JS 6.17.0 typings and runtime.
map.setSky?.({
  'sky-color': t.skyTop,
  'horizon-color': t.skyHorizon,
  'fog-color': t.fog,
  'sky-horizon-blend': 0.6,
  'horizon-fog-blend': 0.7,
  'fog-ground-blend': 0.2,
});
```

- **Fallback if `setSky` is unavailable or looks wrong:** make the map canvas background transparent and place a CSS `linear-gradient(to top, horizon, top)` behind it, fading with the map's pitch. This still produces the dusk gradient in screenshot 3.
- Camera defaults: `pitch: 58`, `bearing: -18`, `zoom: 15.4`, `maxPitch: 78`, `maxZoom: 19`, `minZoom: 12`.
- After a route returns, `map.fitBounds(routeBounds, { padding: { left: 340, right: 340, top: 90, bottom: 120 }, pitch: 58, duration: 1400 })` so the route avoids the side panels.
- Landing orbit: slowly increment bearing with `requestAnimationFrame` until the user interacts (respect `prefers-reduced-motion`).
- Daylight theme: lower pitch (45–50°) and a 35–45° bearing for the isometric clay look of screenshot 1.

## H6. Route rendering and flowing light pulses

The Java API returns `geometry` (GeoJSON LineString). The frontend:

1. Calls `source('route').setData(feature)`.
2. Starts a deck.gl `TripsLayer` using the *same returned coordinates* for a travelling light pulse. The pulse is purely cosmetic.

```ts
// map/route-layer.ts
import { MapLibreOverlay } from '@deck.gl/maplibre';
import { TripsLayer } from '@deck.gl/geo-layers';

const overlay = new MapLibreOverlay({ interleaved: true, layers: [] });
map.addControl(overlay as any);

export function playPulse(coords: [number, number][], color: [number, number, number]) {
  // timestamps = cumulative metres along the Java-returned geometry (visual only)
  const ts = cumulativeMeters(coords);
  const total = ts[ts.length - 1];
  const loop = (now: number) => {
    const t = ((now / 1000) * 220) % (total + 300);       // 220 m/s visual speed
    overlay.setProps({ layers: [ new TripsLayer({
      id: 'pulse',
      data: [{ path: coords, ts }],
      getPath: (d: any) => d.path,
      getTimestamps: (d: any) => d.ts,
      getColor: color, widthMinPixels: 6, capRounded: true, jointRounded: true,
      trailLength: 260, currentTime: t,
    }) ] });
    raf = requestAnimationFrame(loop);
  };
  cancelAnimationFrame(raf); raf = requestAnimationFrame(loop);
}
```

Rules:

- Stop the loop when the route is cleared; honour `prefers-reduced-motion` by showing a static route only.
- Label any moving vehicle marker "Route preview", never "live vehicle". Its position is interpolated along the returned geometry only.
- Optional "Flow" overlay (screenshot 4): run pulses along a sample of road geometries from `roads.geojson`; cap to a few hundred paths for performance and label it a decorative effect.

## H7. Markers, labels and HUD components

**Markers (HTML via `maplibregl.Marker`)**

- Start: filled cyan circle with white ring and pulsing halo.
- Destination: cyan pin with an up-arrow glyph (as in screenshot 3).
- POI: amber pin; category icon inside; hover grows 1.15×. In Ops Neon use orange circle pins as in screenshot 5.
- Waveform marker (screenshot 2): small CSS-animated bar-wave icon used for the *selected* POI or route waypoints.
- Traffic cones and amber work-zone polygon (screenshot 1): shown around closed edges only; label "Simulated road closure".
- Distance chip on the route (screenshot 2's "1.2 km"): an HTML marker at the route midpoint showing total route length from the Java response (`distanceMeters`), formatted as `1.2 km` / `850 m`. It is **route length**, not "turns remaining".

**Glass HUD (CSS)**

```css
.glass {
  background: var(--panel-bg);
  border: 1px solid var(--panel-border);
  border-radius: 18px;
  backdrop-filter: blur(14px) saturate(140%);
  -webkit-backdrop-filter: blur(14px) saturate(140%);
  box-shadow: 0 10px 40px rgba(0,0,0,.35);
  color: var(--text);
}
.metric-value { font-family: var(--font-mono); font-size: 2.1rem; letter-spacing: -0.02em; }
.metric-unit  { font-size: .95rem; color: var(--text-dim); margin-left: .25rem; }
```

- **North indicator:** circular ring with "N" and crosshair ticks; always points north (static) or rotates with bearing, as in screenshot 3.
- **Compass dial:** SVG needle whose rotation is set from `map.getBearing()` on the `rotate` event; clicking it resets bearing to 0.
- **Route-length card:** large number plus unit (screenshot 3 style), algorithm name and mode as small chips.
- **Notification card (screenshot 1):** icon + title "Simulated road closure" + detail line (road name or edge ID). The "Live" chip is replaced with a "Simulation" chip.
- **Left icon rail and top filter pills (screenshot 5):** implemented as the left control rail with icon buttons (Route, Arena, Closures, Places, Layers) and top-bar pills for theme/layer toggles.
- **Mini chart (screenshot 5):** a small area/sparkline in the right rail showing real values only (for example, explored nodes for Dijkstra vs A* across the last few runs). No fabricated series.

## H8. Interaction behaviours that sell the demo

- **Hover road:** thicken `roads-core` for the hovered `edgeId` (feature-state) and show a tooltip with road name and class.
- **Click road (closure mode):** `map.queryRenderedFeatures(point, { layers: ['roads-core'] })` → read `edgeId` → detail card → confirm.
- **Click map (route mode):** send `{ "lat": ..., "lon": ... }` to `POST /api/snap`; Java returns the nearest node; the marker snaps to it; first click sets the source, second sets the destination.
- **Route reveal animation:** animate `line-gradient` or draw-on over ~900 ms using the route geometry from Java (cosmetic).
- **Theme switch:** re-apply tokens to CSS variables and map paints without reloading data.
- **Layer toggles:** buildings, POIs, roads glow, pulses, landuse.

## H9. Performance budget

- Target ≥ 45 fps on a mid-range laptop at 1080p.
- Buildings: aim for < 8,000 extruded polygons in the area; drop tiny buildings (< 20 m²) in preprocessing if needed.
- Roads: simplify geometry to ~1 m tolerance for display; keep full geometry for routing only if required.
- deck.gl pulse: one `TripsLayer` with one path; the optional flow overlay ≤ 300 paths.
- Cap device pixel ratio to 2 for the canvas on high-DPI displays.
- Avoid re-creating sources on every route; use `setData`.
- Use `prefers-reduced-motion` to disable orbit, pulses and marker animation.

## H10. Visual acceptance checklist (compare side by side with the approved screen references)

- [ ] Default view is tilted ≥ 55° with visible depth and extruded buildings.
- [ ] Ground is near-black navy; buildings navy with lighter tops; roads softly glowing blue.
- [ ] Route is the brightest, widest element, with a visible glow. A flowing pulse is optional and is added only if the deck.gl stretch task is completed.
- [ ] Start/destination markers distinct; destination pin has an up-arrow.
- [ ] Distance chip on the route and a glass route-length card in the HUD.
- [ ] Compass and north indicator present and working.
- [ ] POIs are amber pins; category icon visible; popup shows only dataset fields.
- [ ] Closing a road shows a red segment, amber work-zone halo and a notification card; replacement route appears in cyan.
- [ ] Horizon gradient or sky visible at high pitch.
- [ ] Daylight Clay theme resembles screenshot 1; Ops Neon resembles screenshot 5.
- [ ] No Google or other third-party branding; OSM attribution visible.
- [ ] No unsupported claims such as "Live Traffic", "Live Vehicle", measured speed or guaranteed ETA appear in the UI.
- [ ] No text copied from the garbled reference screenshots.

## H11. Honest limits of the visual match

- Screenshots 1 and 4 are rendered/AI images; the web version will be close in colour, depth and lighting, not identical.
- Building shapes and density come from real OSM data near Neerukonda and will look less uniform than the references.
- Missing height tags reduce the skyline effect; the documented fallback extrusion helps only when a real footprint exists, and is display-only.
- The neon theme is available but is not the default because the original spec calls for restraint; the team may promote it to default if preferred.

---


---



## H12. Approved Gemini-generated screen references (authoritative visual baseline)

The four screenshots below are the approved visual references for the actual PATHFINDER X website. They supersede earlier exploratory mood-board images when there is any conflict about application layout or screen composition. The PNG files are included in the `PATHFINDER_X_VISUAL_REFERENCES/` folder next to this Markdown file. Keep that folder beside the Markdown file, or use the complete ZIP bundle so the relative image links work.

### Reference 1 — Explorer, Ops Neon theme (alternate theme)

![PATHFINDER X Explorer — Ops Neon](PATHFINDER_X_VISUAL_REFERENCES/01-explorer-ops-neon.png)

**Use for:** the alternate Ops Neon color theme and its high-energy city-command-centre treatment.

**Preserve:**
- Same Explorer information architecture and controls as Night Cyan.
- Dark purple/navy city environment with magenta, violet and amber accents.
- Cyan and magenta route colors only when their meanings are explicit (for example, primary route versus alternative route). Do not show two route lines with no legend.
- Compact route intelligence panel on the left and compact route metrics panel on the right.
- Floating compass and map controls.

**Corrections before implementation:**
- Remove the duplicate POI Discovery accordion visible in the reference.
- Change the heading `REAL-TIME OPERATIONS` to `ROUTE OPERATIONS` or `ROUTE SUMMARY`.
- Treat any numbers visible in the screenshot as placeholder design content, never as actual route results.
- Use this as an optional theme, not the default application theme.

### Reference 2 — Road Closure Simulator

![PATHFINDER X Road Closure Simulator](PATHFINDER_X_VISUAL_REFERENCES/02-road-closure-simulator.png)

**Use for:** the Simulations screen and the road-closure interaction.

**Preserve:**
- Clearly highlighted closed road with a red core and amber construction/work-zone halo.
- Cyan alternative route calculated by Java after the closure is applied.
- Left-side simulation controls and right-side before/after route comparison.
- A visible `SIMULATED ROAD CLOSURE` notification.
- Distance and estimated-time deltas derived from the two actual route responses.

**Corrections before implementation:**
- Remove the `Traffic Overlay` toggle unless a real traffic dataset is added and documented.
- Remove the `Estimated Delay over Peak Hours` chart. It implies predictive traffic data that is not in scope.
- `Hazard Severity` may be retained only as a user-controlled simulation parameter that changes the visual severity of a simulated obstruction; it must not imply a measured real-world hazard.
- `Avoid Local Barriers` must correspond to actual supported edge closures or documented graph constraints. Do not make it a decorative switch.
- Label the comparison `Original route` and `Recalculated route`; calculate both from Java using the same graph data and clearly identified closure state.
- If a closure makes the destination unreachable, show `No route available with current closures`; do not fabricate a detour.

### Reference 3 — Algorithm Arena

![PATHFINDER X Algorithm Arena](PATHFINDER_X_VISUAL_REFERENCES/03-algorithm-arena.png)

**Use for:** the Algorithm Arena screen and the academic demonstration of Dijkstra versus A*.

**Preserve:**
- Side-by-side Dijkstra and A* metric cards.
- A shared source, destination, cost mode and graph snapshot for fair comparison.
- A central 3D city map that can display the resulting route.
- A comparison chart for actual explored-node counts or other explicitly returned backend measurements.
- A clear `RUN BENCHMARK` action.

**Corrections before implementation:**
- The screenshot's execution times, node counts and path costs are illustrative placeholders. Never hardcode or present them as actual benchmark results.
- Replace the screenshot's `Euclidean Heuristic` label with the actual validated heuristic name, such as `Haversine lower-bound heuristic`, for shortest-distance mode.
- Do not add a simulated speed slider that changes algorithm execution speed or benchmark results. If a playback-speed control is added later, it may change only the animation playback rate.
- Search-graph animation is allowed only when Java returns actual search-event records. Otherwise display a static result comparison and label it accordingly.
- Dijkstra and A* must use the same immutable graph snapshot. Their optimal route costs must agree when the A* heuristic is admissible.

### Reference 4 — Explorer, Night Cyan theme (default)

![PATHFINDER X Explorer — Night Cyan](PATHFINDER_X_VISUAL_REFERENCES/04-explorer-night-cyan.png)

**Use for:** the default application screen and the primary visual implementation target.

**Preserve:**
- Night Cyan color palette and deep navy 3D city.
- Large central map as the dominant visual surface.
- Bright cyan route with a clear core and soft multi-layer glow.
- Restrained left route-control panel and right route-summary panel.
- Top navigation with Explorer, Algorithm Arena, Simulations and Places.
- Engine connection indicator, theme selector, compass and map controls.
- Clear start and destination markers.

**Corrections before implementation:**
- Use neutral placeholders such as `Choose source` and `Choose destination` until the user selects actual graph nodes.
- Route metrics must remain hidden or show an empty state until Java returns a route.
- `Java Engine Connected` must be driven by a successful `/api/health` response, not a hardcoded green indicator.
- Use actual local road/building/POI data. If OSM data is sparse, preserve the visual style without inventing roads, POIs or building footprints.

## H13. Frozen four-screen product design system

Implement exactly these four primary views. They are screens within one application shell, not four separate websites.

| View | Approved reference | Primary purpose | Required implementation |
|---|---|---|---|
| Explorer | Reference 4 (Night Cyan) | Select source/destination and calculate a route | Map, source/destination selection, algorithm and cost mode, route summary, route glow, POIs/layer controls |
| Algorithm Arena | Reference 3 | Compare Dijkstra and A* fairly | Shared input, shared graph snapshot, benchmark action, actual metrics, optional real search-event playback |
| Simulations | Reference 2 | Close road edges and recalculate | Edge selection, closure confirmation, closure state, original/recalculated route comparison, reset |
| Places | Explorer shell and visual language | Discover dataset-backed POIs | Category filters, POI markers, details from dataset, optional route-corridor filter |

### Shared application shell

All four views must share:
- A single top navigation bar and PATHFINDER X brand.
- The same selected area label and map camera conventions.
- The same map canvas when practical; switching views must not unnecessarily recreate the WebGL map.
- Consistent glass panels, typography, spacing, border radii and iconography.
- One theme selector with `Night Cyan` (default), `Ops Neon` (alternate), and `Daylight Clay` (optional/stretch).
- One real backend connection indicator driven by health-check state.
- Responsive behaviour: on narrower screens, panels become collapsible/drawer-based and must not cover the main route interaction.

### Design tokens and hierarchy

Use the existing theme tokens in H2 as the source of truth. The default Night Cyan theme is authoritative. Ops Neon changes presentation colors only; it does not change route data, graph state or algorithm behaviour.

Visual hierarchy:
1. 3D city and selected route.
2. Primary task controls.
3. Route or algorithm results.
4. Secondary simulation/POI/layer controls.
5. Decorative effects.

Do not allow decorative animation, charts or glows to obscure the route or controls. Avoid duplicate controls and redundant labels.

## H14. Visual data truth and implementation acceptance

The generated screenshots are design references, not data sources. All visible values and states must be handled as follows:

| Screenshot element | Required source/behaviour |
|---|---|
| Java Engine Connected | `/api/health` response |
| Route distance | Java `RouteResult.distanceMeters` |
| Estimated travel time | Java `RouteResult.estimatedSeconds`, only when the selected cost mode supports it |
| Nodes explored | Java algorithm metrics |
| Execution time | Java measurement; explain warm-up and variability |
| Dijkstra/A* comparison | Both algorithms on the same graph snapshot and request |
| Original/recalculated route | Two actual Java route calculations with explicitly stated closure states |
| Closed road | `GraphManager.closedEdgeIds` and closure API response |
| POI markers and names | Local dataset/API response only |
| Building footprints | Local OSM-derived building GeoJSON only |
| Building heights | OSM height/levels or clearly marked display-only fallback |
| Compass | Actual map bearing |
| Route animation | Cosmetic effect following Java-returned route geometry; never a live vehicle |
| Search animation | Actual backend search-event records only |

**Forbidden unless separately implemented and backed by a documented source:** live traffic, peak-hour predictions, real-time vehicle positions, real hazard detection, AI route prediction, business ratings/opening hours, and fabricated benchmark series.

### Visual acceptance checklist — approved four-screen version

- [ ] Explorer opens in Night Cyan and follows Reference 4.
- [ ] Ops Neon can be selected as an alternate theme and follows Reference 1.
- [ ] Algorithm Arena follows Reference 3 and displays only backend-sourced metrics.
- [ ] Simulations follows Reference 2 but does not claim live traffic or peak-hour predictions.
- [ ] Places follows the shared Explorer shell and displays only dataset-backed POIs.
- [ ] There is exactly one POI Discovery control/entry point; no duplicate accordion.
- [ ] The `Java Engine Connected` indicator reflects actual API health.
- [ ] Route distance, time, explored nodes and execution time are not fabricated.
- [ ] The route is the brightest and most legible map feature.
- [ ] The closed road and replacement route are visually distinguishable.
- [ ] All four screens share one coherent component and theme system.
- [ ] OSM attribution is visible when OSM data is used.
- [ ] No third-party map branding, screenshot watermark or garbled AI-generated text is copied.
- [ ] Every visible control has a real action or is clearly disabled/not yet available.

### Codex implementation instruction for the approved references

Before writing frontend components, inspect all four bundled PNG references and produce a concise screen-by-screen component plan. Then implement in this order:

1. Build the shared application shell and Explorer in Night Cyan (Reference 4).
2. Connect the real Java health endpoint, graph/map data and route endpoint. Do not display fabricated route metrics.
3. Add the Ops Neon theme (Reference 1) by changing tokens and layer paints only.
4. Add Algorithm Arena (Reference 3) using actual Java comparison results.
5. Add Simulations (Reference 2) using real graph closures and recalculated routes; omit unsupported traffic and peak-hour features.
6. Add Places using the same shell and actual POI data.
7. Compare the running browser implementation against the four references and fix layout, spacing, hierarchy and map-camera differences before adding decorative effects.

The first acceptance milestone remains a working Java-computed route visible in the 3D map. Do not spend the first development hours polishing a static mockup.


# PART I — FROZEN REST API CONTRACT

This contract is authoritative. Every Java controller, frontend request, smoke test, README example and Codex prompt must use these exact methods, paths, field names and enum values. Do not create aliases or silently rename fields.

## I1. Global conventions

- Base URL in development: `http://localhost:7070`.
- All API request and response bodies are UTF-8 JSON, except map endpoints which return GeoJSON FeatureCollections (`application/geo+json` or `application/json`). Each map FeatureCollection includes `datasetId` and `graphVersion` as GeoJSON foreign members for traceability.
- Coordinates in API/GeoJSON coordinate arrays are `[longitude, latitude]`. Snap request objects use named fields `lat` and `lon` to avoid ambiguity.
- IDs are strings and are case-sensitive.
- Enum values are uppercase exactly as listed below.
- All route calculations use a single immutable `GraphSnapshot` captured at request start.
- All successful graph-dependent responses include `graphVersion`. The frontend must refresh closure state if it receives `409 GRAPH_VERSION_CONFLICT`.
- Never calculate a route in TypeScript. The frontend may format, filter and render backend data but must not select graph edges or compute path costs.

## I2. Endpoint index

| Method | Path | Purpose | Success |
|---|---|---|---|
| `GET` | `/api/health` | API and loaded-data status | `200` |
| `GET` | `/api/graph` | Dataset and graph metadata | `200` |
| `GET` | `/api/graph/edges/{edgeId}` | Details for one directed edge | `200` |
| `GET` | `/api/map/roads` | Road GeoJSON for display | `200` |
| `GET` | `/api/map/buildings` | Building-footprint GeoJSON | `200` |
| `GET` | `/api/map/places` | POI GeoJSON | `200` |
| `POST` | `/api/snap` | Snap map click to nearest graph node | `200` |
| `POST` | `/api/route` | Run Dijkstra or A* | `200` |
| `POST` | `/api/compare` | Fair Dijkstra/A* comparison | `200` |
| `GET` | `/api/simulation/closures` | Current closure state | `200` |
| `POST` | `/api/simulation/closures` | Close one edge, optionally its paired direction | `200` |
| `POST` | `/api/simulation/reset` | Clear all runtime closures | `200` |
| `POST` | `/api/map/places/near-route` | Find POIs near Java-returned route edges (stretch) | `200` |

**Frozen places endpoints:** use `GET /api/map/places` for POI GeoJSON and, only if implemented as a stretch feature, `POST /api/map/places/near-route` for Java-computed corridor filtering. Do not create a `/api/places` route or alias.

## I3. `GET /api/health`

Example response:

```json
{
  "status": "ok",
  "application": "PATHFINDER X",
  "datasetLoaded": true,
  "datasetId": "srm-neerukonda-osm-YYYYMMDD",
  "graphVersion": 1,
  "nodeCount": 0,
  "directedEdgeCount": 0,
  "warnings": []
}
```

Counts above are schema examples only; the implementation must return actual loaded values. If the routing dataset cannot load, the server should either fail startup with a clear diagnostic or return a service-unavailable health state. Do not report `datasetLoaded: true` for synthetic data unless the returned `datasetId` clearly identifies it as a fixture.

## I4. `GET /api/graph`

Example response:

```json
{
  "datasetId": "srm-neerukonda-osm-YYYYMMDD",
  "datasetName": "SRM University-AP / Neerukonda bounded road graph",
  "source": "OpenStreetMap",
  "retrievedAt": "YYYY-MM-DD",
  "attribution": "© OpenStreetMap contributors",
  "graphVersion": 1,
  "nodeCount": 0,
  "directedEdgeCount": 0,
  "physicalRoadCount": 0,
  "bounds": {
    "west": 0.0,
    "south": 0.0,
    "east": 0.0,
    "north": 0.0
  },
  "supportedCostModes": ["SHORTEST_DISTANCE"],
  "warnings": []
}
```

Replace every zero and example value with data-derived values. The bounding box is WGS84 longitude/latitude. `supportedCostModes` includes `ESTIMATED_FASTEST` only when all traversable edges have a valid tagged or documented assumed speed.

## I5. Map GeoJSON endpoints

`GET /api/map/roads`, `GET /api/map/buildings` and `GET /api/map/places` return valid GeoJSON `FeatureCollection` objects.

- **Roads:** each rendered physical road segment has a stable `edgeId` for its canonical directed edge, `pairedEdgeId` (or `null` for a one-way edge), `physicalRoadId`, `roadType`, and optional `name`. The Java graph still contains the directed edge records needed for route computation. A closure request with `closePairedDirection: true` closes the paired direction when one exists.
- **Buildings:** polygon or multipolygon footprints with `id`, `height`, `minHeight` and `heightSource`. `heightSource` is `osm-height`, `osm-levels` or `fallback`.
- **Places:** point features with `id`, `name`, `category` and available source tags. Do not add ratings, opening hours or popularity unless the data actually contains them.
- Empty datasets must return an empty FeatureCollection, not `null` or malformed JSON.

Example empty/valid shape:

```json
{
  "type": "FeatureCollection",
  "features": []
}
```

## I6. `GET /api/graph/edges/{edgeId}`

Returns the exact directed edge used by the routing graph and its runtime closure status:

```json
{
  "id": "edge-123",
  "from": "node-a",
  "to": "node-b",
  "distanceMeters": 125.5,
  "speedKph": null,
  "speedSource": null,
  "roadType": "residential",
  "name": null,
  "pairedEdgeId": "edge-124",
  "physicalRoadId": "road-45",
  "closed": false,
  "graphVersion": 1
}
```

Unknown IDs return `404 EDGE_NOT_FOUND`.

## I7. `POST /api/snap`

Request:

```json
{ "lat": 16.0, "lon": 80.0 }
```

Response:

```json
{
  "nodeId": "node-123",
  "node": { "id": "node-123", "lat": 16.0, "lon": 80.0, "name": null },
  "snapDistanceMeters": 18.4,
  "graphVersion": 1
}
```

Use a backend-configured maximum snap distance (default 150 m; configurable, bounded to a safe range). If there is no nearby node, return `422 NO_NEARBY_NODE`. Validate finite latitude and longitude and their legal ranges. The frontend sends coordinates only; Java chooses the nearest node.

## I8. `POST /api/route`

Request:

```json
{
  "sourceNodeId": "node-a",
  "destinationNodeId": "node-z",
  "algorithm": "ASTAR",
  "costMode": "SHORTEST_DISTANCE"
}
```

Allowed `algorithm`: `DIJKSTRA`, `ASTAR`.  
Allowed `costMode`: `SHORTEST_DISTANCE`, `ESTIMATED_FASTEST`.

Response:

```json
{
  "algorithm": "ASTAR",
  "costMode": "SHORTEST_DISTANCE",
  "sourceNodeId": "node-a",
  "destinationNodeId": "node-z",
  "nodeIds": ["node-a", "node-b", "node-z"],
  "edgeIds": ["edge-1", "edge-2"],
  "geometry": {
    "type": "LineString",
    "coordinates": [[80.0, 16.0], [80.001, 16.001], [80.002, 16.002]]
  },
  "distanceMeters": 245.8,
  "estimatedSeconds": null,
  "cost": 245.8,
  "costUnit": "METRES",
  "timeSource": null,
  "exploredNodeCount": 18,
  "settledNodeCount": 14,
  "relaxationCount": 29,
  "queuePushCount": 30,
  "executionTimeNanos": 120000,
  "heuristicMode": "HAVERSINE",
  "datasetId": "srm-neerukonda-osm-YYYYMMDD",
  "graphVersion": 1
}
```

Numbers and IDs above are illustrative schema values, not a result or performance claim. For Dijkstra, `heuristicMode` is `null`; for A*, it is `HAVERSINE` or `ZERO_FALLBACK`. The implementation returns actual values. In shortest-distance mode `costUnit` is `METRES`. In fastest mode `costUnit` is `SECONDS`, `estimatedSeconds` and `cost` are the estimated travel seconds, and `timeSource` identifies `TAGGED`, `ASSUMED` or `MIXED`. Do not return fastest mode if any traversable edge lacks a usable speed. `distanceMeters` always remains the physical route length, separate from `cost`.

For shortest-distance mode, `estimatedSeconds` may be `null` when travel-time inputs are unavailable. If populated, it must be explicitly labelled an estimate.

## I9. `POST /api/compare`

Request:

```json
{
  "sourceNodeId": "node-a",
  "destinationNodeId": "node-z",
  "costMode": "SHORTEST_DISTANCE"
}
```

Response:

```json
{
  "datasetId": "srm-neerukonda-osm-YYYYMMDD",
  "graphVersion": 1,
  "costMode": "SHORTEST_DISTANCE",
  "warmupRuns": 2,
  "measuredRuns": 7,
  "sameOptimalCost": true,
  "dijkstra": {
    "route": { "algorithm": "DIJKSTRA" },
    "medianExecutionTimeNanos": 150000,
    "medianExploredNodeCount": 22
  },
  "astar": {
    "route": { "algorithm": "ASTAR" },
    "medianExecutionTimeNanos": 110000,
    "medianExploredNodeCount": 15
  }
}
```

The abbreviated nested route objects above show the shape only; the real response must include the full route-result schema from I8 for both algorithms. Use the same immutable graph snapshot, source, destination, cost mode and closed-edge set. Warm up both algorithms (two runs each), then perform seven measured runs each in alternating order. Report medians, not a single best run. The benchmark measures algorithm execution only, excluding HTTP serialization, map rendering and network latency. `sameOptimalCost` is computed from actual returned route costs with a documented floating-point tolerance. If costs differ beyond tolerance, return a diagnostic and do not claim a fair successful comparison.

## I10. Closures and graph versions

### `GET /api/simulation/closures`

```json
{
  "graphVersion": 2,
  "closedEdgeIds": ["edge-123", "edge-124"]
}
```

### `POST /api/simulation/closures`

Request:

```json
{
  "edgeId": "edge-123",
  "closePairedDirection": true,
  "expectedGraphVersion": 1
}
```

Response:

```json
{
  "graphVersion": 2,
  "closedEdgeIds": ["edge-123", "edge-124"],
  "closedNow": ["edge-123", "edge-124"]
}
```

If `expectedGraphVersion` is supplied and is stale, return `409 GRAPH_VERSION_CONFLICT` with the current graph version. Unknown edge IDs return `404 EDGE_NOT_FOUND`. If the request repeats an existing closure, treat it idempotently and do not increment the graph version unless the set of closed edges actually changes. `closePairedDirection: false` closes only the requested directed edge. `true` also closes `pairedEdgeId` when present.

### `POST /api/simulation/reset`

Request:

```json
{ "expectedGraphVersion": 2 }
```

`expectedGraphVersion` may be omitted. Response:

```json
{ "graphVersion": 3, "closedEdgeIds": [], "reset": true }
```

Reset clears all runtime closures. Increment `graphVersion` only if the closure set changed. No closure state is persisted in `edges.json`.

## I11. Optional `POST /api/map/places/near-route` (stretch)

Request:

```json
{
  "edgeIds": ["edge-1", "edge-2"],
  "radiusMeters": 250
}
```

Java validates the edge IDs and computes the corridor against the stored route-edge geometry. Response is a GeoJSON FeatureCollection plus metadata:

```json
{
  "type": "FeatureCollection",
  "features": [],
  "radiusMeters": 250,
  "matchedPlaceCount": 0,
  "datasetId": "srm-neerukonda-osm-YYYYMMDD",
  "graphVersion": 1
}
```

The frontend must not invent or calculate route-corridor membership. Implement this endpoint only after the core API and routing milestones are complete.

## I12. Error response format

All API errors use one shape:

```json
{
  "error": {
    "code": "NO_ROUTE",
    "message": "No route exists between the selected nodes with the current closures.",
    "details": {}
  }
}
```

Use these status/code mappings:

| HTTP | Code | Meaning |
|---|---|---|
| `400` | `INVALID_REQUEST` | Missing, malformed or unsupported request field/enum |
| `404` | `NODE_NOT_FOUND` / `EDGE_NOT_FOUND` | Requested ID does not exist |
| `409` | `GRAPH_VERSION_CONFLICT` | Client's expected graph version is stale |
| `422` | `NO_ROUTE` | No route exists in the current directed graph/snapshot |
| `422` | `NO_NEARBY_NODE` | Map click is outside configured snapping distance |
| `422` | `FASTEST_MODE_UNAVAILABLE` | Valid speed values are not available for all traversable edges |
| `503` | `DATASET_UNAVAILABLE` | Routing dataset is not loaded or cannot be served |
| `500` | `INTERNAL_ERROR` | Unexpected server error; log stack trace server-side, do not expose secrets |

No stack trace is returned to the browser. Validation messages should identify the field or offending edge where safe.

---

# PART J — EMPTY-FOLDER BOOTSTRAP AND BUILD CONFIGURATION

This is the required starting sequence. It replaces every assumption that a starter repository exists.

## J1. Create the project folder

In PowerShell:

```powershell
mkdir pathfinder-x
cd pathfinder-x
code .
```

Open this empty folder in Codex. Optionally initialise version control immediately:

```powershell
git init
```

Git is recommended for team safety but is not required to compile the first milestone. No remote GitHub repository is assumed or required.

## J2. Install and verify the toolchain

Install a JDK 17 or newer, Maven 3.9 or newer, and Node.js 20.19+ or 22.12+ with npm. Then open a new PowerShell terminal and verify:

```powershell
java -version
javac -version
mvn -version
node -v
npm -v
```

If using winget, the JDK and Maven can be installed with:

```powershell
winget install --id EclipseAdoptium.Temurin.17.JDK -e
winget install --id Apache.Maven -e
```

Restart the terminal after installation if PATH has changed. Install the VS Code Java Extension Pack and Maven for Java extensions if they are not already present.

## J3. Create the folder structure

Codex must create the Part D tree from an empty folder. Start with only the directories and essential files needed for the first build; do not create dozens of empty classes for future stretch features.

Minimum first milestone files:

```text
pathfinder-x/
├── pom.xml
├── .gitignore
├── README.md
├── run-backend.bat
├── frontend/
│   ├── package.json
│   ├── vite.config.ts
│   ├── index.html
│   └── src/
│       ├── main.ts
│       └── style.css
├── data/
│   ├── fixtures/
│   └── processed/
└── src/
    ├── main/java/com/pathfinderx/Main.java
    └── test/java/com/pathfinderx/
```

Expand the tree only as corresponding modules are implemented. The authoritative Java package root is **`com.pathfinderx`**. Never mix it with `com.pathfinder` or `com.pathfinderx` variants.

## J4. Complete Maven `pom.xml`

Create this complete Maven file at the project root. It includes the compiler, test and execution plugins; `mvn compile exec:java` is therefore configured rather than assumed.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>

  <groupId>com.pathfinderx</groupId>
  <artifactId>pathfinder-x</artifactId>
  <version>1.0.0</version>
  <name>PATHFINDER X</name>
  <description>3D Smart City Route Intelligence and Pathfinding Visualization System</description>

  <properties>
    <maven.compiler.release>17</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    <javalin.version>7.2.4</javalin.version>
    <jackson.version>2.23.0</jackson.version>
    <junit.version>6.1.3</junit.version>
    <slf4j.version>2.0.17</slf4j.version>
  </properties>

  <dependencies>
    <dependency>
      <groupId>io.javalin</groupId>
      <artifactId>javalin</artifactId>
      <version>${javalin.version}</version>
    </dependency>
    <dependency>
      <groupId>com.fasterxml.jackson.core</groupId>
      <artifactId>jackson-databind</artifactId>
      <version>${jackson.version}</version>
    </dependency>
    <dependency>
      <groupId>org.slf4j</groupId>
      <artifactId>slf4j-simple</artifactId>
      <version>${slf4j.version}</version>
      <scope>runtime</scope>
    </dependency>
    <dependency>
      <groupId>org.junit.jupiter</groupId>
      <artifactId>junit-jupiter</artifactId>
      <version>${junit.version}</version>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-compiler-plugin</artifactId>
        <version>3.16.0</version>
        <configuration>
          <release>${maven.compiler.release}</release>
          <encoding>${project.build.sourceEncoding}</encoding>
        </configuration>
      </plugin>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-surefire-plugin</artifactId>
        <version>3.6.1</version>
        <configuration>
          <useModulePath>false</useModulePath>
        </configuration>
      </plugin>
      <plugin>
        <groupId>org.codehaus.mojo</groupId>
        <artifactId>exec-maven-plugin</artifactId>
        <version>3.6.4</version>
        <configuration>
          <mainClass>com.pathfinderx.Main</mainClass>
        </configuration>
      </plugin>
    </plugins>
  </build>
</project>
```

Javalin 7 requires Java 17 or newer. In Javalin 7, register **all routes inside** the `Javalin.create(config -> { ... })` block before `.start(...)`; do not use the old pattern of calling `app.get(...)` after startup.

## J5. Javalin 7 server wiring rules

The implementation should follow this structure (controller method names are illustrative and will be created by Codex):

```java
package com.pathfinderx;

import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "7070"));

        // Load and validate the configured dataset before accepting route requests.
        // Create GraphManager and services before defining handlers.
        Path dist = Path.of("frontend", "dist").toAbsolutePath();
        Javalin app = Javalin.create(config -> {
            config.routes.get("/api/health", ctx -> ctx.json(Map.of("status", "ok")));

            // Register every other Part I route here, through controllers/services.
            // Javalin 7 routes are registered during Javalin.create configuration.

            // Only register frontend files when `npm run build` has created the dist folder.
            if (Files.isDirectory(dist) && Files.isRegularFile(dist.resolve("index.html"))) {
                config.staticFiles.add(files -> {
                    files.hostedPath = "/";
                    files.directory = dist.toString();
                    files.location = Location.EXTERNAL;
                });
                config.spaRoot.addFile("/", dist.resolve("index.html").toString(), Location.EXTERNAL);
            }
        });

        app.start(port);
    }
}
```

This is a wiring illustration, not a complete application: the comment placeholder must be replaced with real DTOs and service calls. Do not pass a comment or placeholder expression to a compiler. If the production frontend has not been built yet, run the Vite development server instead of expecting `frontend/dist` to exist.

For error handling, register Javalin 7 exception handlers inside `config.routes.exception(...)`; return the Part I error envelope and log the real exception on the server. Do not expose stack traces to the browser.

## J6. Frontend bootstrap

From the project root:

```powershell
npm create vite@latest frontend -- --template vanilla-ts
cd frontend
npm install maplibre-gl@6.17.0
```

After installing, keep `frontend/package-lock.json` under version control. MapLibre's bundled worker must be configured before creating the first map when using the Vite worker-url import:

```ts
import { setWorkerUrl } from 'maplibre-gl';
import maplibreWorkerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url';

setWorkerUrl(maplibreWorkerUrl);
```

Put this setup in the frontend entry module before constructing a `Map`. The Vite TypeScript template should include `vite/client` types so the `?worker&url` import is recognized. Then make sure `frontend/package.json` has these scripts (keep any generated scripts that are also useful):

```json
{
  "scripts": {
    "dev": "vite --host 127.0.0.1",
    "build": "tsc -b && vite build",
    "preview": "vite preview --host 127.0.0.1"
  }
}
```

If Codex adds deck.gl after the core map works, install compatible packages together:

```powershell
npm install @deck.gl/core@9.4.1 @deck.gl/layers@9.4.1 @deck.gl/geo-layers@9.4.1 @deck.gl/maplibre@9.4.1
```

Use `MapLibreOverlay` from `@deck.gl/maplibre`, not `MapboxOverlay` from `@deck.gl/mapbox`. Do not add Three.js unless the map, route, algorithm comparison and closure simulator already work.

## J7. Vite development proxy

Create `frontend/vite.config.ts` so frontend requests use relative `/api/...` URLs and Vite forwards them to Javalin. This avoids enabling broad CORS for local development.

```ts
import { defineConfig } from 'vite';

export default defineConfig({
  server: {
    host: '127.0.0.1',
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:7070',
        changeOrigin: true
      }
    }
  }
});
```

The frontend `api.ts` must call paths such as `/api/health` and `/api/map/places`, never hard-code separate hostnames into every fetch call.

## J8. Windows run scripts

Create `run-backend.bat` at the project root:

```bat
@echo off
setlocal
cd /d "%~dp0"
call mvn compile exec:java
if errorlevel 1 pause
```

Create `run-dev.bat` at the project root:

```bat
@echo off
setlocal
start "PATHFINDER X - Java API" cmd /k "cd /d ""%~dp0"" && mvn compile exec:java"
start "PATHFINDER X - Vite UI" cmd /k "cd /d ""%~dp0frontend"" && npm run dev"
```

Create `run.bat` for the production-style local demo:

```bat
@echo off
setlocal
cd /d "%~dp0"

if not exist "frontend\package-lock.json" (
  echo Frontend lockfile missing. Run npm install inside frontend first.
  pause
  exit /b 1
)

pushd frontend
call npm ci
if errorlevel 1 goto frontend_fail
call npm run build
if errorlevel 1 goto frontend_fail
popd

call mvn clean package
if errorlevel 1 goto backend_fail
call mvn exec:java
if errorlevel 1 goto backend_fail
exit /b 0

:frontend_fail
popd
pause
exit /b 1

:backend_fail
pause
exit /b 1
```

If Codex finds a quoting issue with `run-dev.bat` on the local machine, it may replace the script with two simple separately run commands documented in README; the documented commands remain authoritative:

```powershell
# Terminal 1, project root
mvn compile exec:java

# Terminal 2, project root
cd frontend
npm run dev
```

Development URL: `http://127.0.0.1:5173`.  
Production-style local demo URL after frontend build: `http://127.0.0.1:7070`.

## J9. First-build verification gate

Before implementing pathfinding, Codex must prove all of the following:

```powershell
mvn -q test
mvn compile
```

`mvn compile exec:java` must start the Javalin process and `GET http://127.0.0.1:7070/api/health` must return valid JSON. The Vite dev server must start and render a simple application shell. Do not proceed to graph/algorithm work until these basic processes start cleanly.

---

# PART K — 48-HOUR BUILD ORDER AND IMPLEMENTATION GATES

The project is ambitious for 48 hours. The order below is mandatory. A later visual feature must never delay the first Java-computed route appearing on the map.

| Time window | Build target | Exit gate |
|---|---|---|
| Hours 0–2 | Empty-folder bootstrap, Maven/Javalin skeleton, Vite skeleton, Git init if desired | Java tests pass, health endpoint works, Vite page loads |
| Hours 2–6 | Node/Edge/Graph models, loader, validator, tiny labelled fixture | Invalid IDs/weights fail clearly; valid fixture loads |
| Hours 6–10 | Dijkstra + route reconstruction + tests | Known shortest paths and unreachable case pass |
| Hours 10–13 | A* + admissibility checks + tests | A* and Dijkstra return equal optimal costs on tested fixtures |
| Hours 13–17 | `/api/route`, DTOs, frontend API client, basic MapLibre shell | One route calculated in Java and rendered in browser |
| Hours 17–22 | Verified small OSM extract and geometry export; if unavailable, stay on labelled fixture | Road data passes validator and stable IDs match GeoJSON |
| Hours 22–27 | 3D building extrusion, route glow, Night Cyan HUD | Core route remains visible; no fake building geometry |
| Hours 27–32 | Comparison endpoint and road closure/reroute | Same snapshot comparison; closure changes path or correctly reports no path |
| Hours 32–36 | POIs and corridor (only if data and core are stable) | Places are source-backed and API contract passes |
| Hours 36–42 | Tests, error handling, UI polish, responsive state, documentation | All critical acceptance checks pass |
| Hours 42–48 | Freeze features, test clean startup, rehearse presentation and viva | Repeatable 4–6 minute demo; no untested feature added |

**Hard stop:** after hour 36, do not begin new major features. Fix defects, improve demo reliability and rehearse.

## K1. Codex milestone prompts

Run these sequentially in the same project. Do not ask Codex to implement every part at once.

### Prompt 1 — Build the empty project skeleton

```text
Read PATHFINDER_X_FINAL_V2.md, especially Parts A, D, I and J. The open folder is empty; there is no pre-existing repository or starter code. Create the initial project from scratch: root Maven pom.xml exactly aligned with Part J4, Javalin 7 Main.java using config.routes during Javalin.create, Vite vanilla-TypeScript frontend, vite.config.ts proxy, .gitignore, README, a concise API-CONTRACT.md copied from Part I, TEAM-TASKS.md derived from Part L, run-backend.bat and a minimal health endpoint. Do not implement graph algorithms yet. Run mvn test, mvn compile and npm run build. Fix all failures and report the exact files created and commands tested. Do not claim tests passed unless they actually ran.
```

### Prompt 2 — Models and graph loader

```text
Implement immutable Node, Coordinate and Edge models, Graph, GraphLoader and GraphValidator under package com.pathfinderx. Follow Parts E, F and I exactly. Edge is directed and has no blocked/closed field. edges.json has no blocked property. Keep a stable edgesById index and adjacency lists. Validate IDs, references, coordinates, positive finite lengths and speeds. Add tests for malformed and valid data. Keep the app compiling.
```

### Prompt 3 — Dijkstra

```text
Implement DijkstraAlgorithm with java.util.PriorityQueue, stale-entry skipping, predecessor-edge tracking, deterministic tie-breaking and AlgorithmMetrics. Add PathReconstructor that returns ordered node IDs, edge IDs, physical distance and a correctly oriented GeoJSON LineString. Test shortest path, equal-cost alternatives, source equals destination, unreachable destination, directed one-way edge and closure exclusion through a snapshot. Do not build A* yet.
```

### Prompt 4 — GraphManager and A*

```text
Implement GraphManager with an immutable base graph, runtime closedEdgeIds set, monotonically increasing graphVersion and immutable GraphSnapshot. No blocked state may exist in Edge or data files. Implement AStarAlgorithm. Haversine is allowed only when GraphValidator proves each edge's distanceMeters is at least the Haversine distance between its endpoint nodes within the documented 0.5 m tolerance. If validation fails, do not use the Haversine heuristic. Use the safe `h = 0` fallback, expose `heuristicMode = "ZERO_FALLBACK"` in the result and explain that A* behaves like Dijkstra for that dataset. Do not silently use an unsafe heuristic. For fastest mode, use a proven max-speed lower bound or disable the mode. Add optimal-cost equivalence tests with Dijkstra.
```

### Prompt 5 — API contract

```text
Implement every core endpoint in Part I using Javalin 7 route registration inside Javalin.create config.routes. Use the exact paths, HTTP methods, request fields, response fields, status codes and error envelope. The single places route is GET /api/map/places; never introduce /api/places. Include route, compare, snap, graph, edge detail, map GeoJSON and closure endpoints. Add API integration/smoke tests. Implement near-route POIs only after the core endpoints work.
```

### Prompt 6 — Vite and MapLibre display

```text
Build the frontend in Vite + TypeScript + MapLibre GL JS. Use the self-authored local style from Part H; use only backend-served roads/buildings/places GeoJSON. Implement source/destination map clicks by POSTing coordinates to /api/snap; Java chooses the node. Implement route submission by POST /api/route and render the returned LineString. Do not compute a path in TypeScript. Make the first complete vertical slice work before advanced dashboard effects.
```

### Prompt 7 — Visual system

```text
Implement Part H's Night Cyan theme first: dark navy ground, real OSM building footprints extruded, roads with restrained glow, cyan returned route with a multi-layer halo, start/end markers, glass HUD, compass and distance card. If building height is absent, use the deterministic display-only fallback in Part E and label it in the legend. If footprint geometry is absent, do not synthesize buildings. Prioritize clarity and route visibility over visual effects.
```

### Prompt 8 — Comparison and closures

```text
Implement /api/compare using one immutable graph snapshot, 2 warmups and 7 measured runs per algorithm, alternating order and reporting medians. Implement POST /api/simulation/closures and POST /api/simulation/reset. Respect expectedGraphVersion and return 409 GRAPH_VERSION_CONFLICT when stale. Closing a two-way physical road closes its paired direction only when requested. Recalculate through Java and render the actual returned alternative path. No route means show NO_ROUTE.
```

### Prompt 9 — POIs and finishing details

```text
Load only source-backed OSM POIs and render category markers with honest metadata. If route-corridor discovery is implemented, use POST /api/map/places/near-route so Java performs the corridor calculation. Add optional deck.gl pulse only after the map and closure simulator are stable. Keep animation cosmetic and label moving markers Route Preview, never Live Vehicle.
```

### Prompt 10 — Final verification

```text
Perform a complete release audit against Parts I, J, K and L of PATHFINDER_X_FINAL_V2.md. Search for endpoint mismatches, a `blocked`/`closed` field on Edge or edges.json, wrong Java package paths, old Javalin 6 post-start route registration, @deck.gl/mapbox imports, hardcoded fake metrics, client-side route calculation, missing OSM attribution, unlabelled fixture data and unlabelled fallback heights. Run mvn clean test, mvn package, npm ci and npm run build. Exercise the PowerShell smoke tests from Part L. Fix issues, update README and report only tests that actually passed.
```

---

# PART L — TEAM DIVISION, TESTS AND DEMO READINESS

## L1. Four-member responsibility split

Assign one owner per area. Every member must follow Part I's contract and must not rename fields independently.

| Member | Owns | Must deliver | Avoid changing without agreement |
|---|---|---|---|
| 1 — Graph and Dijkstra | Node/Edge/Graph, loader, validation, Dijkstra, path reconstruction | Tested directed graph and shortest route | API DTO names, frontend files |
| 2 — A*, metrics and simulation | A*, heuristic validation, GraphManager snapshots, closures, compare service | Optimal A*, safe closure state, truthful comparison | Graph model fields without coordination |
| 3 — Frontend and visual design | Vite, TypeScript, MapLibre, themes, HUD, map interactions | Click-to-snap, route rendering, responsive UI | Backend route calculations or API paths |
| 4 — OSM and integration support | OSM extract, preprocessing, GeoJSON, POIs, data metadata, integration tests/docs | Valid local data with attribution and consistent IDs | Algorithm implementation without coordination |

Choose one integration lead (the member most comfortable with Git/Codex). The lead owns Part I, merges changes, protects the main branch and runs end-to-end tests. The lead should not rewrite all four members' work at the last minute.

## L2. Git workflow (recommended, from the new folder)

```powershell
git init
git add .
git commit -m "chore: create PATHFINDER X scaffold"
```

After the first commit, use short-lived branches if the team is collaborating through GitHub. A remote GitHub repository is optional; if used, create it only after local initialization and do not commit secrets, raw huge extracts or `node_modules` / `target` / `frontend/dist` unless intentionally required.

Suggested branches:

- `feature/graph-dijkstra`
- `feature/astar-simulation`
- `feature/frontend-map`
- `feature/osm-data`

Merge only when the contributor has run their module tests. Keep the API contract in the main branch as the source of truth.

## L3. Core algorithm tests

At minimum, create JUnit tests for:

1. A small graph where the shortest route is known by hand.
2. Two equal-cost paths (deterministic behaviour is documented).
3. A directed one-way edge with no reverse path.
4. A disconnected destination (`NO_ROUTE`).
5. Source equals destination (zero edges, zero distance).
6. Duplicate node/edge IDs rejected.
7. Missing endpoint node rejected.
8. Negative, zero, NaN or infinite edge distance rejected.
9. Edge length shorter than endpoint Haversine distance rejected for Haversine-heuristic use.
10. Dijkstra and A* return equal optimal cost on admissible test graphs.
11. Closed edge excluded from a route snapshot.
12. Old snapshots remain unchanged after GraphManager closure updates.
13. Closing a paired road closes both directed edges only when requested.
14. Reset clears closures and increments version only when state changes.
15. Fastest mode is rejected when usable speed data is incomplete.

## L4. PowerShell API smoke tests

Run with the backend started. These examples use placeholder node/edge IDs; replace them with actual IDs from `GET /api/graph` and the loaded dataset.

```powershell
# Health
Invoke-RestMethod http://127.0.0.1:7070/api/health

# Graph metadata
Invoke-RestMethod http://127.0.0.1:7070/api/graph

# Places — frozen endpoint; do not change this to /api/places
Invoke-RestMethod http://127.0.0.1:7070/api/map/places

# Snap a map coordinate (replace with a point inside the verified data boundary)
$snapped = Invoke-RestMethod -Method Post `
  -Uri http://127.0.0.1:7070/api/snap `
  -ContentType 'application/json' `
  -Body '{"lat":16.0,"lon":80.0}'

# Route (replace node IDs with real IDs from the snap/graph response)
$routeBody = @{
  sourceNodeId = 'node-a'
  destinationNodeId = 'node-z'
  algorithm = 'DIJKSTRA'
  costMode = 'SHORTEST_DISTANCE'
} | ConvertTo-Json
Invoke-RestMethod -Method Post `
  -Uri http://127.0.0.1:7070/api/route `
  -ContentType 'application/json' `
  -Body $routeBody

# Current closures
Invoke-RestMethod http://127.0.0.1:7070/api/simulation/closures
```

For the remaining map endpoints, verify that each returns a valid GeoJSON FeatureCollection:

```powershell
Invoke-RestMethod http://127.0.0.1:7070/api/map/roads
Invoke-RestMethod http://127.0.0.1:7070/api/map/buildings
Invoke-RestMethod http://127.0.0.1:7070/api/map/places
```

The coordinate values and node IDs above are examples only. Do not use them as real SRM AP coordinates or node identifiers without checking the extracted dataset.

## L5. Visual and functional acceptance checklist

### Core application

- [ ] New empty folder can be built using only the instructions in this document.
- [ ] `mvn clean test` succeeds.
- [ ] `mvn compile exec:java` starts Javalin on port 7070.
- [ ] `npm run build` succeeds in `frontend`.
- [ ] Vite `/api` proxy reaches Javalin in development.
- [ ] `GET /api/map/places` is used consistently; no `/api/places` alias exists.
- [ ] `GET /api/map/roads`, `/buildings` and `/places` return valid FeatureCollections.
- [ ] A route is computed in Java and drawn from the Java-returned geometry.
- [ ] Dijkstra and A* pass correctness tests and agree on optimal cost for tested inputs.
- [ ] Closure changes Java graph state, increments graph version and leads to a real reroute or a truthful NO_ROUTE state.
- [ ] The UI shows actual backend metrics and labels estimates/simulations correctly.

### Visual system

- [ ] Default Night Cyan view is tilted with visible depth and extruded building footprints where data exists.
- [ ] Ground is near-black navy; buildings are navy; roads have restrained blue glow.
- [ ] Route is the brightest and widest map element, with a clear glow.
- [ ] Start and destination markers are distinct; distance card uses Java's `distanceMeters`.
- [ ] Compass responds to map bearing and can reset north.
- [ ] POI markers are based on returned places only.
- [ ] Road closure shows a clear simulated work-zone effect and a route recalculated by Java.
- [ ] Daylight Clay and Ops Neon are optional theme variants, not prerequisites for the first demo.
- [ ] OSM attribution is visible when OSM data is used.
- [ ] Building-height fallback is disclosed as display-only.
- [ ] No third-party map branding, garbled reference text, fabricated analytics, live-traffic claims or fake vehicle tracking appear.

## L6. Demo script (4–6 minutes)

1. **Opening (30 seconds):** Explain PATHFINDER X as a local graph-based routing and visualization prototype.
2. **City view (45 seconds):** Show the bounded study area, road network, available building extrusions, POIs and OSM attribution.
3. **Route (60 seconds):** Select two map points, show Java snapping to graph nodes, run Dijkstra, and show returned route length and metrics.
4. **Algorithm Arena (60 seconds):** Run Dijkstra and A* on the same snapshot; compare actual explored nodes and median execution measurements; explain that A* is not guaranteed to be faster.
5. **Closure (60 seconds):** Close a road segment, show closure state/version and calculate an alternative route. If no alternative exists, show that truthfully.
6. **Architecture/viva (60 seconds):** Explain adjacency list, priority queue, heuristic, immutable snapshot and REST API.
7. **Limitations (20 seconds):** State that traffic is simulated or not modelled, fastest time is estimated only when speed assumptions exist, and building heights may include display-only fallbacks.

## L7. Viva topics to prepare

- Why represent the road network as a directed weighted graph?
- What are vertices, edges, edge weights and adjacency lists?
- How do one-way roads map to directed edges?
- How does Dijkstra use a priority queue?
- Why does Dijkstra require non-negative edge costs?
- What are `g(n)`, `h(n)` and `f(n)` in A*?
- What makes a heuristic admissible and consistent?
- Why is Haversine a lower bound only when edge-length validation passes?
- Why is `h = 0` a safe fallback, and why does it remove A*’s heuristic advantage?
- What is route reconstruction and why store predecessor edges?
- How are unreachable destinations handled?
- Why are closure states stored outside immutable Edge objects?
- What is a graph snapshot and why is its version returned?
- What makes the Dijkstra/A* comparison fair?
- Why keep `cost`, `distanceMeters` and `estimatedSeconds` separate?
- Why does GeoJSON use `[longitude, latitude]`?
- What does fill extrusion do in MapLibre?
- Which parts are actual algorithms and which parts are purely visual?

---

# PART M — DATA, SECURITY, PERFORMANCE AND MAINTENANCE RULES

## M1. Synthetic fixture policy

Unit tests should use tiny synthetic graphs. A demo fixture may also be used if OSM extraction is delayed, but every view and README label must say `SYNTHETIC DEMO DATA`. Do not give synthetic roads real business names, imply they are actual roads or display the real selected geography label as if data were verified. Keep fixtures separate from `data/processed` production OSM data.

The default data directory is `data/processed` and must contain validated `nodes.json` and `edges.json`. If absent, the backend should fail startup with a clear message or require an explicit `PATHFINDER_DATASET=fixture` switch. Never silently substitute fixtures while claiming the local OSM dataset is loaded.

## M2. OSM attribution and data provenance

- Display `© OpenStreetMap contributors` in the map UI and README whenever OSM content is used.
- Include the OSM copyright/attribution link: https://www.openstreetmap.org/copyright
- Record retrieval date, bounding box, tags queried, preprocessing tool/version, counts, dropped-feature reasons and assumptions in `dataset-metadata.json`.
- Use Overpass responsibly; extract only a bounded area and save the raw source response locally for reproducibility when permitted.
- Do not claim the extraction boundary is the official campus boundary. It is a project-selected study area.

## M3. Building height and footprint policy

1. Use valid OSM `height` where provided; parse units carefully.
2. Otherwise use `building:levels × 3.2 m` and set `heightSource = "osm-levels"`.
3. Otherwise assign a deterministic display-only fallback from 8–18 m based on stable OSM ID; set `heightSource = "fallback"`.
4. If no building footprint exists, do not invent a polygon or claim complete 3D coverage.
5. Show a legend note: `Building heights partly estimated for display` whenever a fallback exists.

The fallback controls visual extrusion only. It is not measurement data, does not affect routing and must not be reused in analysis.

## M4. Security and robustness

- Bind only to loopback (`127.0.0.1`) for the local demo unless the team deliberately configures a trusted LAN environment.
- Validate all request bodies and numeric values; reject NaN, infinity, out-of-range coordinates and unsupported enum values.
- Do not interpolate user input into filesystem paths or SQL.
- Restrict edge IDs to known graph objects.
- Set reasonable limits on route corridor radius and coordinate snap distance.
- Log diagnostics server-side; never return stack traces, local paths or secrets to the browser.
- No API keys are required by the default app. If an optional external service is added, never hard-code its secret.

## M5. Performance rules

- Keep the road graph bounded to a few kilometres initially.
- Use adjacency lists and `PriorityQueue`; avoid O(V²) scans.
- Use a spatial index for nearest-node snapping if the graph size makes linear search noticeable. For a very small fixture, a simple linear scan is acceptable as the first correct implementation.
- Capture one immutable graph snapshot per route/comparison call.
- Keep route computation off the browser thread; use the Java API.
- Keep the number of 3D building features manageable; simplify display geometry separately from routing geometry.
- Add deck.gl pulses only after the map and route are stable. Respect `prefers-reduced-motion` and cancel animation loops when the route is cleared or the view is disposed.
- Do not target or claim a specific frame rate until measured on the actual demo laptop.

## M6. Release freeze checklist

Before the final demo, confirm:

- [ ] The full app starts from a clean checkout/new folder using documented steps.
- [ ] `mvn clean test` and `npm ci && npm run build` both pass.
- [ ] All Part I endpoint paths and JSON fields match exactly.
- [ ] No `/api/places` route, Javalin 6 post-start route registration or `@deck.gl/mapbox` import remains.
- [ ] No `blocked` field exists in edges JSON, Edge model, GeoJSON or persisted source data.
- [ ] The only mutable closure owner is GraphManager.
- [ ] A* heuristic safety is validated against the actual loaded graph.
- [ ] Same optimal cost is demonstrated for Dijkstra/A* on admissible fixtures.
- [ ] Route result metrics are generated by Java, not hard-coded.
- [ ] Synthetic data, assumed speeds, simulated closures and display-only heights are labelled.
- [ ] OSM attribution and dataset provenance are present.
- [ ] The team rehearsed the exact demo on the presentation laptop.

---

# REFERENCES — VERSION AND API DOCUMENTATION

These links are for implementation verification; they are not additional project dependencies.

- [Javalin 7 documentation](https://javalin.io/documentation) — Java 17 requirement, config-time route registration, static files and SPA root.
- [Maven Exec Plugin](https://www.mojohaus.org/exec-maven-plugin/) — `exec:java` configuration.
- [MapLibre GL JS documentation](https://maplibre.org/maplibre-gl-js/docs/) — map layers, GeoJSON, extrusion and camera APIs.
- [deck.gl with MapLibre](https://deck.gl/docs/developer-guide/base-maps/using-with-maplibre) — `MapLibreOverlay` integration.
- [OpenStreetMap copyright and attribution](https://www.openstreetmap.org/copyright) — attribution and licensing information.
- [Overpass Turbo](https://overpass-turbo.eu/) — bounded OSM data extraction.
- [OSMnx documentation](https://osmnx.readthedocs.io/) — optional offline graph/data preprocessing.

**Final operating instruction:** Build in order, validate every milestone, and protect the Java routing engine from frontend shortcuts. A smaller application that works end-to-end is better than a larger visual prototype with fake routing.
