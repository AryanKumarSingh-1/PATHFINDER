# Data preparation

The source extract is stored in `data/raw/`. Java owns OSM parsing, road intersection splitting, direction handling, distance and speed provenance, graph construction and validation, building/POI/land-use extraction, and processed GeoJSON/JSON export. No Python script constructs routing edges.

From the project root, run:

```bat
scripts\process-osm.bat
```

The script runs `mvn compile exec:java@process-osm` and writes `nodes.json`, `edges.json`, `places.json`, the roads/buildings/places/landuse GeoJSON, and `dataset-metadata.json` under `data/processed/`. It copies the generated land-use GeoJSON into `frontend/public/map-data/` for the local MapLibre source. It reads the bounded raw OSM file in `data/raw/` and preserves OSM attribution and the selected bounding box in the metadata.

Road `distanceMeters` is the sum of Haversine lengths along the stored way geometry. `speedSource` is `tagged` for a parseable OSM `maxspeed`, otherwise `assumed` for the documented class table. Fallback building heights are deterministic display-only values. The preprocessor reports disconnected component sizes and validates the Haversine lower bound before the graph is loaded by the application.
