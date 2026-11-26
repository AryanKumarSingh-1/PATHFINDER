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
