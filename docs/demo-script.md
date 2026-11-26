# PATHFINDER X Demo Script (4–6 minutes)

## 1. Open the city view (30–45 seconds)

Start with the default Night Cyan Explorer. Point out the OSM attribution, the local Java engine status, the tilted MapLibre scene, the available building extrusions, the cyan Java route, and the OSM place markers. Expand **Dataset & provenance** to show the study-area counts and that the bounding box is project-selected rather than an official campus boundary.

Mention that 556 of 609 imported building heights use a deterministic display-only fallback, shown in the map legend. Road-class speeds are estimates; there is no live traffic feed.

## 2. Pick route endpoints and calculate (about 60 seconds)

Choose the source pick control, then click an area of the map. Explain that the browser sends only latitude/longitude and Java's `SnapService` returns the nearest valid OSM road node. Repeat for the destination. Select Dijkstra and **Shortest distance**, then calculate. Read the returned distance, estimated travel time, nodes explored, graph version, and Java execution time from the right panel.

Switch to A* and calculate again. Explain that Haversine is used only because the imported graph passed the admissibility lower-bound validation. The route is returned by Java; MapLibre only renders its geometry.

## 3. Compare the algorithms (about 60 seconds)

Open **Algorithm Arena** and run the benchmark. The right HUD shows Java's median execution time, median nodes explored, path cost, warm-up count, alternating measurement count, and graph version. Point out that both algorithms use the same graph snapshot and that A* is not guaranteed to be faster on every request.

## 4. Simulate a closure (about 60 seconds)

Open **Simulations**. The default mapped edge is selected from the verified OSM route pair. Run **Simulate Closure**. Point to the selected OSM segment, the GraphManager graph-version change, the red/amber closure mark, the newly calculated Java route, and the before/after distance comparison. Run **Reset Closures** and show that the closed-edge layer clears and the route returns to the open graph.

## 5. Explore places (30–45 seconds)

Open **Places**, toggle a category, and click an amber OSM marker. The popup shows only the source name/category/ID. Explain that ratings, opening status, and traffic are not inferred or fabricated.

## 6. Close with architecture and limits (30–45 seconds)

Summarize the directed weighted graph, Java Dijkstra/A*, validated Haversine heuristic, immutable snapshots, GraphManager-owned closures, frozen REST API, and MapLibre visualization. The real study-area extract has six weakly connected components and sparse building coverage compared with the approved generated city images; the app preserves that source data instead of adding invented blocks. The closure is simulated, travel times are estimates, and building fallback heights are visual only.
