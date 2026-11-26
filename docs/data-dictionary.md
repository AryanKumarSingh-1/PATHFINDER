# PATHFINDER X Data Dictionary

## Source and processing

The local dataset is the official OpenStreetMap API response saved at `data/raw/srm-neerukonda-osm-20261111.osm`, retrieved 11 November 2026 for the project-selected bounding box `west=80.490, south=16.447, east=80.522, north=16.480`. The box is a study area, not an official campus boundary. OSM attribution is shown in the app and linked from the README.

`OsmDataProcessor` uses Java StAX to read the original OSM tags and Java code to construct the routing graph and all processed exports. It classifies `highway`, access restrictions, direction, `maxspeed`, names, building heights/levels, common POI tags, and land use where present. Excluded road classes and access reasons are counted in the generated metadata.

## Current processed dataset

Counts are from `data/processed/dataset-metadata.json`, generated from the saved raw extract:

| Dataset item | Count / result | Meaning |
|---|---:|---|
| Raw OSM nodes / ways / relations | 4,986 / 868 / 6 | Objects in the bounded source response |
| Routing nodes | 318 | Junction/end nodes retained in the road graph |
| Directed edges | 792 | One-way-aware route edges |
| Physical road features | 397 | Mapped road segments, each with a stable selectable ID |
| OSM building footprints | 609 | Imported building polygons; no missing footprints are invented |
| Display-only fallback heights | 556 | Deterministic 8–18 m values when OSM height/levels are absent |
| OSM places | 22 | Named or tagged amenity/shop/tourism/leisure/office features |
| Land-use polygons | 57 | Imported OSM land-use features |
| Weakly connected graph components | 6 | Sizes: 279, 15, 12, 6, 4, 2 nodes |
| Haversine heuristic validation | Safe | Every accepted edge passed the endpoint-distance lower-bound check |
| Speed provenance | 792 assumed | No edge has a parseable observed/tagged `maxspeed` in this extract |

Speeds are estimated by road class and are used only for `ESTIMATED_FASTEST`. They are not traffic observations. Closures are user-triggered simulations. Building heights do not affect routing.

## Processed files

| File | Contents |
|---|---|
| `nodes.json` | `id` (stable `osm-node-*` ID), `lat`, `lon`, optional `name` |
| `edges.json` | `id`, `from`, `to`, `distanceMeters`, `speedKph`, `speedSource`, `roadType`, optional `name`, `oneway`, `pairedEdgeId`, `physicalRoadId`, oriented `geometry`, `osmWayId` |
| `roads.geojson` | One line feature per selectable physical segment. `edgeId` matches the canonical selectable graph edge; `pairedEdgeId` identifies the reverse edge where applicable. Route calculations still use directed graph edges. |
| `buildings.geojson` | OSM polygon plus `id`, `height`, `minHeight`, `heightSource`, optional `name`, and source `building` classification |
| `places.json` | Stable OSM ID, optional name, category, coordinate, and available source tags |
| `places.geojson` | Point FeatureCollection rendered by MapLibre; way-derived POI points use the mean of source geometry vertices |
| `landuse.geojson` | OSM land-use polygons rendered with a subdued fill |
| `dataset-metadata.json` | Source URL/date/bounds/attribution, raw and processed counts, included/excluded road classes, component sizes, speed/height policies, heuristic result, known limitations, and a Java-verified demo route/closure pair |

Distances are sums of Haversine segment lengths along the stored OSM way geometry. GeoJSON coordinates are `[longitude, latitude]`; snap requests use named `lat` and `lon` fields. A `speedSource` of `tagged` means a valid OSM `maxspeed` was parsed; `assumed` means the documented class estimate was applied. A `heightSource` of `fallback` is a deterministic display-only height.

## Runtime API data

The exact API fields and status/error behavior are frozen in [`API-CONTRACT.md`](../API-CONTRACT.md). Route responses include the Java algorithm, cost mode, node and edge sequences, oriented geometry, distance, estimated seconds (when speed data is complete), explored/settled counts, execution duration, heuristic mode, dataset ID, and graph version. Comparison timings are medians over alternating Java runs on one snapshot. Closure responses report GraphManager's versioned state.
