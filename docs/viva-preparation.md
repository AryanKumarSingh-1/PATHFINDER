# PATHFINDER X Viva Preparation

## Core ideas

**Why use a directed weighted graph?** Roads have direction rules, and route edges carry distance or estimated travel-time costs. A one-way street is represented by only the permitted directed edge; a two-way street has paired directed edges.

**What are vertices, edges, and an adjacency list?** A vertex is a road junction/end point; an edge is a directed road segment between two nodes. `Graph` stores the nodes and edges, with outgoing-edge lists so the search visits only neighbors.

**How does Dijkstra work?** It uses a priority queue ordered by the best known accumulated cost `g(n)`. It repeatedly settles the cheapest unsettled node and relaxes its outgoing edges. Non-negative edge costs are required for its optimality guarantee.

**What do `g(n)`, `h(n)`, and `f(n)` mean in A*?** `g(n)` is the cost so far, `h(n)` estimates the remaining cost, and `f(n)=g(n)+h(n)` sets the queue priority. An admissible heuristic never overestimates the true remaining cost.

**Why can Haversine be used here?** The Java validator checked every imported directed edge against the great-circle distance between its endpoints. With route distance formed from those edge lengths, Haversine remains a lower bound. If that validation fails for a dataset, A* uses `h=0` (`ZERO_FALLBACK`), which is safe but behaves like Dijkstra for ordering.

**How is a route reconstructed?** The search records each node's predecessor edge when it improves the best cost. `PathReconstructor` walks those edges backward from the destination, reverses them, and concatenates their correctly oriented source geometry.

**How are unreachable destinations handled?** The search exhausts reachable nodes and returns the contract's `NO_ROUTE` error. The frontend clears the previous path when no route is available; it does not invent a fallback line.

**Why keep `cost`, `distanceMeters`, and `estimatedSeconds` separate?** The selected optimization determines `cost` and its unit. Distance remains a physical distance, while estimated seconds are available only when all edges have usable speed values. In this dataset those speeds are road-class assumptions, not live traffic observations.

## Runtime safety and API

**Why are closure states outside `Edge`?** Edges and graph topology stay immutable. `GraphManager` owns the mutable set of closed edge IDs and publishes new versioned `GraphSnapshot` instances after changes.

**What does a graph snapshot protect?** A route or comparison reads one immutable graph/closure view for its whole computation. A concurrent closure cannot change the graph halfway through that request. The graph version makes the view traceable to the response.

**How is paired closure applied?** The request identifies a known edge. If `closePairedDirection` is true and that edge has a paired ID, GraphManager closes both. One-way edges have no paired edge. Reset clears closures and increments the graph version only when state changes.

**What makes the benchmark fair?** Java captures one snapshot, warms both algorithms, alternates which algorithm runs first, measures repeated runs, and reports medians for elapsed nanoseconds and explored-node count. The comparison also checks equal optimal cost.

**Why does the browser not route?** The frontend sends node IDs or a coordinate to the frozen Java API. Java returns snapped nodes, path geometry, costs, and metrics. The browser only presents those results on the map.

**Why are GeoJSON coordinates ordered `[longitude, latitude]`?** GeoJSON uses x/y order, which maps to longitude/latitude for WGS84. The snap API uses explicitly named `lat` and `lon` fields to prevent accidental swaps.

## Visual/data questions

**What does MapLibre fill extrusion do?** It renders each imported building polygon as a 3D prism using its height properties. OSM heights/levels are used when available; a deterministic 8–18 m fallback is used for display only when both are absent.

**Which project data is measured?** Road/building/place geometry and source tags come from the bounded OSM response. No live traffic or vehicle feed is connected. All road speeds in this extract are estimates; closure effects are simulations; fallback building heights are not measurements.

**Why is the scene less dense than the generated reference images?** The routing extract contains 609 real building footprints concentrated in part of the study area. A separate 8 km visual context adds 51,332 OSM footprints and 8,829 OSM road ways, but large sparse areas remain. The app cannot add fictional blocks and still claim OSM-backed geometry, so it uses the real footprints, subdued road styling and an actual Java route.

**Is there a 3D car model?** No. The user requested that it be removed. The route preview is an inline SVG navigation arrow that follows Java-returned route geometry and moves the follow camera; Three.js and model-loading code are not part of the frontend.
