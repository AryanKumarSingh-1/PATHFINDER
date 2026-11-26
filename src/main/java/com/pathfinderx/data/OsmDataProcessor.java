package com.pathfinderx.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.pathfinderx.algorithm.DijkstraAlgorithm;
import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.algorithm.SearchResult;
import com.pathfinderx.graph.Graph;
import com.pathfinderx.graph.GraphBuilder;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.graph.GraphValidator;
import com.pathfinderx.model.Coordinate;
import com.pathfinderx.model.CostMode;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

/** Builds routing and map-display data directly from the bounded OSM XML using Java. */
public final class OsmDataProcessor {
    public static final String DATASET_ID = "srm-neerukonda-osm-20261111";
    public static final String DATASET_NAME = "SRM University-AP / Neerukonda bounded road graph";
    public static final String PROCESSOR_VERSION = "PATHFINDER X Java OSM Processor 1.0.0";
    public static final String RETRIEVED_AT = "2026-11-11";
    private static final String ATTRIBUTION = "© OpenStreetMap contributors";
    private static final Bounds BOUNDS = new Bounds(80.490, 16.447, 80.522, 16.480);
    private static final double EARTH_RADIUS_METERS = 6_371_008.8;
    private static final Pattern NUMBER = Pattern.compile("^\\s*([0-9]+(?:\\.[0-9]+)?)");
    private static final Set<String> DRIVABLE_ROAD_TYPES = Set.of(
            "motorway", "motorway_link", "trunk", "trunk_link", "primary", "primary_link", "secondary",
            "secondary_link", "tertiary", "tertiary_link", "unclassified", "residential", "living_street",
            "service", "track");
    private static final Map<String, Double> ASSUMED_SPEEDS_KPH = Map.ofEntries(
            Map.entry("motorway", 80.0), Map.entry("motorway_link", 45.0), Map.entry("trunk", 60.0),
            Map.entry("trunk_link", 40.0), Map.entry("primary", 50.0), Map.entry("primary_link", 35.0),
            Map.entry("secondary", 40.0), Map.entry("secondary_link", 30.0), Map.entry("tertiary", 35.0),
            Map.entry("tertiary_link", 25.0), Map.entry("unclassified", 25.0), Map.entry("residential", 25.0),
            Map.entry("living_street", 10.0), Map.entry("service", 15.0), Map.entry("track", 15.0));
    private static final Set<String> POI_TAG_KEYS = Set.of("amenity", "shop", "tourism", "leisure", "office");

    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public ProcessedDataset process(Path inputOsmXml, Path outputDirectory) throws IOException, XMLStreamException {
        OsmDocument osm = readOsm(inputOsmXml);
        BuildResult built = buildGraph(osm);
        Graph graph = built.graph();
        List<GeoJsonFeature> roads = buildRoadFeatures(built.roadSegments());
        BuildingResult buildings = buildBuildings(osm);
        List<PlaceRecord> placeRecords = buildPlaces(osm);
        List<GeoJsonFeature> places = buildPlaceFeatures(placeRecords);
        List<GeoJsonFeature> landuse = buildLanduse(osm);
        Map<String, Object> metadata = buildMetadata(osm, graph, built, roads.size(), buildings, placeRecords.size(), landuse.size());

        Files.createDirectories(outputDirectory);
        mapper.writeValue(outputDirectory.resolve("nodes.json").toFile(), new ArrayList<>(graph.nodes().values()));
        mapper.writeValue(outputDirectory.resolve("edges.json").toFile(), new ArrayList<>(graph.edgesById().values()));
        mapper.writeValue(outputDirectory.resolve("roads.geojson").toFile(), new GeoJsonFeatureCollection(roads, DATASET_ID));
        mapper.writeValue(outputDirectory.resolve("buildings.geojson").toFile(), new GeoJsonFeatureCollection(buildings.features(), DATASET_ID));
        mapper.writeValue(outputDirectory.resolve("places.json").toFile(), placeRecords);
        mapper.writeValue(outputDirectory.resolve("places.geojson").toFile(), new GeoJsonFeatureCollection(places, DATASET_ID));
        mapper.writeValue(outputDirectory.resolve("landuse.geojson").toFile(), new GeoJsonFeatureCollection(landuse, DATASET_ID));
        mapper.writeValue(outputDirectory.resolve("dataset-metadata.json").toFile(), metadata);
        return new ProcessedDataset(graph, metadata, new GeoJsonFeatureCollection(roads, DATASET_ID),
                new GeoJsonFeatureCollection(buildings.features(), DATASET_ID),
                new GeoJsonFeatureCollection(places, DATASET_ID), new GeoJsonFeatureCollection(landuse, DATASET_ID));
    }

    /**
     * Builds a separate visual-only OSM context set. This method deliberately never constructs or writes a routing graph;
     * callers keep the original bounded extract as the only input to nodes.json and edges.json.
     */
    public VisualContextDataset processVisualContext(Path contextOsmXml, Path coreProcessedDirectory,
                                                     Path outputDirectory, Path publicMapData,
                                                     double bufferKilometers) throws IOException, XMLStreamException {
        if (!Double.isFinite(bufferKilometers) || bufferKilometers < 2.0 || bufferKilometers > 8.0) {
            throw new IllegalArgumentException("Visual context buffer must be between 2 and 8 km.");
        }
        OsmDocument osm = readOsm(contextOsmXml);
        Set<String> coreBuildingIds = readFeatureIds(coreProcessedDirectory.resolve("buildings.geojson"), "id");
        Set<String> coreRoadWayIds = readFeatureIds(coreProcessedDirectory.resolve("roads.geojson"), "osmWayId");
        Set<String> coreLanduseIds = readFeatureIds(coreProcessedDirectory.resolve("landuse.geojson"), "id");

        BuildingResult allBuildings = buildBuildings(osm);
        List<GeoJsonFeature> contextBuildings = allBuildings.features().stream()
                .filter(feature -> !coreBuildingIds.contains(String.valueOf(feature.properties().get("id"))))
                .map(this::asVisualContextFeature)
                .toList();
        List<GeoJsonFeature> contextRoads = buildVisualContextRoads(osm, coreRoadWayIds).stream()
                .map(this::asVisualContextFeature).toList();
        List<GeoJsonFeature> laneMarkings = buildVisualLaneMarkings(osm).stream()
                .map(this::asVisualContextFeature).toList();
        List<GeoJsonFeature> crossings = buildVisualCrossings(osm).stream()
                .map(this::asVisualContextFeature).toList();
        List<GeoJsonFeature> contextLanduse = buildLanduse(osm).stream()
                .filter(feature -> !coreLanduseIds.contains(String.valueOf(feature.properties().get("id"))))
                .map(this::asVisualContextFeature)
                .toList();

        Bounds contextBounds = osm.bounds() == null ? expandedBounds(bufferKilometers) : osm.bounds();
        String boundsText = String.format(Locale.ROOT, "%.5f,%.5f,%.5f,%.5f",
                contextBounds.west(), contextBounds.south(), contextBounds.east(), contextBounds.north());
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("datasetId", DATASET_ID + "-visual-context");
        metadata.put("source", "OpenStreetMap API map endpoint (sequential cached tiles merged by element type and OSM ID)");
        metadata.put("sourceUrl", "https://api.openstreetmap.org/api/0.6/map");
        Path manifestPath = contextOsmXml.resolveSibling(contextOsmXml.getFileName().toString().replace(".osm", ".manifest.json"));
        com.fasterxml.jackson.databind.JsonNode acquisition = Files.exists(manifestPath) ? mapper.readTree(manifestPath.toFile()) : null;
        List<String> tileUrls = acquisition != null && acquisition.has("tiles")
                ? StreamSupport.stream(acquisition.path("tiles").spliterator(), false)
                .map(tile -> "https://api.openstreetmap.org/api/0.6/map?bbox=" + tile.path("bbox").asText()).toList()
                : contextTileUrls(contextBounds);
        metadata.put("tileSourceUrls", tileUrls);
        metadata.put("retrievalMethod", "Sequential cached OSM API map requests cover the recorded context bounds. Oversized requests are subdivided; duplicate nodes, ways and relations are merged by element type and OSM ID.");
        metadata.put("retrievedAt", acquisition == null ? RETRIEVED_AT : acquisition.path("retrievedAt").asText(RETRIEVED_AT));
        metadata.put("attribution", ATTRIBUTION);
        metadata.put("license", "Open Database License (ODbL)");
        metadata.put("bounds", contextBounds);
        metadata.put("bufferKilometers", bufferKilometers);
        metadata.put("routingDatasetId", DATASET_ID);
        metadata.put("visualContextOnly", true);
        metadata.put("rawNodeCount", osm.nodes().size());
        metadata.put("rawWayCount", osm.ways().size());
        metadata.put("rawRelationCount", osm.relations().size());
        metadata.put("buildingCount", contextBuildings.size());
        metadata.put("buildingFallbackHeightCount", contextBuildings.stream()
                .filter(feature -> "fallback".equals(feature.properties().get("heightSource"))).count());
        metadata.put("roadWayCount", contextRoads.size());
        metadata.put("laneMarkedRoadWayCount", laneMarkings.size());
        metadata.put("crossingNodeCount", crossings.size());
        metadata.put("landuseFeatureCount", contextLanduse.size());
        metadata.put("deduplication", "Context features whose stable OSM IDs occur in the core dataset are omitted.");
        metadata.put("buildingHeightPolicy", "OSM height, then OSM levels × 3.2 m, then deterministic display-only fallback from the stable OSM ID.");
        metadata.put("roadVisualPolicy", "Road width styling uses OSM width or lanes tags when present, then a documented highway-class display hierarchy; it is not a measured width. Lane marking overlays are emitted only for OSM lane_markings=yes ways. Crossing points are emitted only for OSM crossing nodes and retain their marking tags.");
        metadata.put("visualDistancePolicy", "Each visual-context feature includes display-only distance in kilometres from the nearest point on the unchanged routing-study bounds. It supports atmospheric perspective only and does not alter geometry, routing, or source tags.");

        Files.createDirectories(outputDirectory);
        GeoJsonFeatureCollection buildings = new GeoJsonFeatureCollection(contextBuildings, DATASET_ID + "-visual-context");
        GeoJsonFeatureCollection roads = new GeoJsonFeatureCollection(contextRoads, DATASET_ID + "-visual-context");
        GeoJsonFeatureCollection markings = new GeoJsonFeatureCollection(laneMarkings, DATASET_ID + "-visual-context");
        GeoJsonFeatureCollection crossingPoints = new GeoJsonFeatureCollection(crossings, DATASET_ID + "-visual-context");
        GeoJsonFeatureCollection landuse = new GeoJsonFeatureCollection(contextLanduse, DATASET_ID + "-visual-context");
        mapper.writeValue(outputDirectory.resolve("buildings.geojson").toFile(), buildings);
        mapper.writeValue(outputDirectory.resolve("roads.geojson").toFile(), roads);
        mapper.writeValue(outputDirectory.resolve("lane-markings.geojson").toFile(), markings);
        mapper.writeValue(outputDirectory.resolve("crossings.geojson").toFile(), crossingPoints);
        mapper.writeValue(outputDirectory.resolve("landuse.geojson").toFile(), landuse);
        mapper.writeValue(outputDirectory.resolve("metadata.json").toFile(), metadata);

        if (publicMapData != null) {
            Path publicContext = publicMapData.resolve("visual-context");
            Files.createDirectories(publicContext);
            Files.copy(outputDirectory.resolve("buildings.geojson"), publicContext.resolve("buildings.geojson"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(outputDirectory.resolve("roads.geojson"), publicContext.resolve("roads.geojson"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(outputDirectory.resolve("lane-markings.geojson"), publicContext.resolve("lane-markings.geojson"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(outputDirectory.resolve("crossings.geojson"), publicContext.resolve("crossings.geojson"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(outputDirectory.resolve("landuse.geojson"), publicContext.resolve("landuse.geojson"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(outputDirectory.resolve("metadata.json"), publicContext.resolve("metadata.json"), StandardCopyOption.REPLACE_EXISTING);
        }
        return new VisualContextDataset(contextBounds, contextBuildings.size(), contextRoads.size(), contextLanduse.size(), metadata);
    }

    private Set<String> readFeatureIds(Path collectionPath, String property) throws IOException {
        JsonNode root = mapper.readTree(collectionPath.toFile());
        Set<String> ids = new LinkedHashSet<>();
        for (JsonNode feature : root.path("features")) {
            JsonNode id = feature.path("properties").path(property);
            if (id.isValueNode() && !id.isNull()) ids.add(id.asText());
        }
        return ids;
    }

    private List<GeoJsonFeature> buildVisualContextRoads(OsmDocument osm, Set<String> coreRoadWayIds) {
        List<GeoJsonFeature> features = new ArrayList<>();
        for (OsmWay way : osm.ways().values()) {
            String highway = way.tags.get("highway");
            if (highway == null || roadExclusionReason(way.tags) != null || coreRoadWayIds.contains(way.id)) continue;
            List<Coordinate> geometry = coordinates(way.nodeIds, osm.nodes());
            if (geometry.size() < 2) continue;
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", "osm-way-" + way.id);
            properties.put("osmWayId", way.id);
            properties.put("roadType", highway);
            properties.put("name", way.tags.get("name"));
            properties.put("width", positiveNumberTag(way.tags.get("width")));
            properties.put("lanes", positiveNumberTag(way.tags.get("lanes")));
            properties.put("surface", way.tags.get("surface"));
            properties.put("laneMarkings", way.tags.get("lane_markings"));
            properties.put("lit", way.tags.get("lit"));
            properties.put("visualContextOnly", true);
            features.add(new GeoJsonFeature("Feature", new GeoJsonGeometry("LineString", geometry), properties));
        }
        return List.copyOf(features);
    }

    private List<GeoJsonFeature> buildVisualLaneMarkings(OsmDocument osm) {
        List<GeoJsonFeature> features = new ArrayList<>();
        for (OsmWay way : osm.ways().values()) {
            if (!"yes".equalsIgnoreCase(way.tags.get("lane_markings"))) continue;
            List<Coordinate> geometry = coordinates(way.nodeIds, osm.nodes());
            if (geometry.size() < 2) continue;
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", "osm-way-" + way.id);
            properties.put("osmWayId", way.id);
            properties.put("roadType", way.tags.get("highway"));
            properties.put("lanes", positiveNumberTag(way.tags.get("lanes")));
            properties.put("width", positiveNumberTag(way.tags.get("width")));
            properties.put("laneMarkings", "yes");
            properties.put("visualContextOnly", true);
            features.add(new GeoJsonFeature("Feature", new GeoJsonGeometry("LineString", geometry), properties));
        }
        return List.copyOf(features);
    }

    private List<GeoJsonFeature> buildVisualCrossings(OsmDocument osm) {
        List<GeoJsonFeature> features = new ArrayList<>();
        for (OsmNode node : osm.nodes().values()) {
            if (!"crossing".equals(node.tags.get("highway")) && !node.tags.containsKey("crossing")) continue;
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", "osm-node-" + node.id);
            properties.put("osmNodeId", node.id);
            properties.put("crossing", node.tags.get("crossing"));
            properties.put("crossingMarkings", node.tags.get("crossing:markings"));
            properties.put("visualContextOnly", true);
            features.add(new GeoJsonFeature("Feature", new GeoJsonGeometry("Point", new Coordinate(node.lon, node.lat)), properties));
        }
        return List.copyOf(features);
    }

    private Double positiveNumberTag(String tag) {
        if (tag == null) return null;
        Matcher matcher = NUMBER.matcher(tag);
        if (!matcher.find()) return null;
        double value = Double.parseDouble(matcher.group(1));
        String normalized = tag.toLowerCase(Locale.ROOT);
        if (normalized.contains("ft") || normalized.contains("feet") || normalized.contains("′") || normalized.contains("'")) {
            value *= 0.3048;
        }
        return Double.isFinite(value) && value > 0 ? value : null;
    }

    private GeoJsonFeature asVisualContextFeature(GeoJsonFeature feature) {
        Map<String, Object> properties = new LinkedHashMap<>(feature.properties());
        properties.put("visualContextOnly", true);
        properties.put("visualDistanceKm", visualDistanceKilometers(feature.geometry()));
        return new GeoJsonFeature(feature.type(), feature.geometry(), properties);
    }

    private double visualDistanceKilometers(GeoJsonGeometry geometry) {
        List<Coordinate> coordinates = new ArrayList<>();
        collectCoordinates(geometry.coordinates(), coordinates);
        if (coordinates.isEmpty()) return 0;
        double longitude = coordinates.stream().mapToDouble(Coordinate::longitude).average().orElse(BOUNDS.west());
        double latitude = coordinates.stream().mapToDouble(Coordinate::latitude).average().orElse(BOUNDS.south());
        double nearestLongitude = Math.max(BOUNDS.west(), Math.min(BOUNDS.east(), longitude));
        double nearestLatitude = Math.max(BOUNDS.south(), Math.min(BOUNDS.north(), latitude));
        return GraphValidator.haversineMeters(nearestLatitude, nearestLongitude, latitude, longitude) / 1_000.0;
    }

    private void collectCoordinates(Object value, List<Coordinate> output) {
        if (value instanceof Coordinate coordinate) {
            output.add(coordinate);
        } else if (value instanceof Iterable<?> values) {
            for (Object item : values) collectCoordinates(item, output);
        }
    }

    private Bounds expandedBounds(double bufferKilometers) {
        double centerLatitudeRadians = Math.toRadians((BOUNDS.south() + BOUNDS.north()) / 2.0);
        double latitudeDelta = bufferKilometers * 1_000.0 / (EARTH_RADIUS_METERS * Math.PI / 180.0);
        double longitudeDelta = latitudeDelta / Math.cos(centerLatitudeRadians);
        return new Bounds(BOUNDS.west() - longitudeDelta, BOUNDS.south() - latitudeDelta,
                BOUNDS.east() + longitudeDelta, BOUNDS.north() + latitudeDelta);
    }

    private List<String> contextTileUrls(Bounds bounds) {
        double middleLongitude = (bounds.west() + bounds.east()) / 2.0;
        double middleLatitude = (bounds.south() + bounds.north()) / 2.0;
        List<Bounds> tiles = List.of(
                new Bounds(bounds.west(), bounds.south(), middleLongitude, middleLatitude),
                new Bounds(middleLongitude, bounds.south(), bounds.east(), middleLatitude),
                new Bounds(bounds.west(), middleLatitude, middleLongitude, bounds.north()),
                new Bounds(middleLongitude, middleLatitude, bounds.east(), bounds.north()));
        return tiles.stream().map(tile -> "https://api.openstreetmap.org/api/0.6/map?bbox="
                + String.format(Locale.ROOT, "%.5f,%.5f,%.5f,%.5f", tile.west(), tile.south(), tile.east(), tile.north()))
                .toList();
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--visual-context".equals(args[0])) {
            if (args.length < 5) {
                throw new IllegalArgumentException("Usage: --visual-context <context.osm> <core-processed-dir> <context-output-dir> <public-map-data-dir> [buffer-km]");
            }
            double bufferKilometers = args.length > 5 ? Double.parseDouble(args[5]) : 5.0;
            VisualContextDataset context = new OsmDataProcessor().processVisualContext(Path.of(args[1]), Path.of(args[2]),
                    Path.of(args[3]), Path.of(args[4]), bufferKilometers);
            System.out.printf("Processed visual-only OSM context: %d buildings, %d road ways, %d lane-marking ways, %d crossings, %d land-use features.%n",
                    context.buildingCount(), context.roadWayCount(), context.metadata().get("laneMarkedRoadWayCount"),
                    context.metadata().get("crossingNodeCount"), context.landuseFeatureCount());
            return;
        }
        Path input = args.length > 0 ? Path.of(args[0]) : Path.of("data", "raw", "srm-neerukonda-osm-20261111.osm");
        Path output = args.length > 1 ? Path.of(args[1]) : Path.of("data", "processed");
        OsmDataProcessor processor = new OsmDataProcessor();
        ProcessedDataset result = processor.process(input, output);
        Path publicMapData = null;
        if (args.length > 2) {
            publicMapData = Path.of(args[2]);
            Files.createDirectories(publicMapData);
            Files.copy(output.resolve("landuse.geojson"), publicMapData.resolve("landuse.geojson"), StandardCopyOption.REPLACE_EXISTING);
            Files.copy(output.resolve("dataset-metadata.json"), publicMapData.resolve("dataset-metadata.json"), StandardCopyOption.REPLACE_EXISTING);
        }
        System.out.printf("Processed %s: %d graph nodes, %d directed edges, %d road features, %d buildings, %d places.%n",
                DATASET_ID, result.graph().nodes().size(), result.graph().edgesById().size(),
                result.roads().features().size(), result.buildings().features().size(), result.places().features().size());
        System.out.println("Haversine heuristic safe: " + result.graph().validation().haversineHeuristicSafe());
        System.out.println("Alternative route pair: " + result.metadata().get("closureDemoPair"));
        if (args.length > 3) {
            double bufferKilometers = args.length > 4 ? Double.parseDouble(args[4]) : 2.0;
            VisualContextDataset context = processor.processVisualContext(Path.of(args[3]), output,
                    output.resolve("visual-context"), publicMapData, bufferKilometers);
            System.out.printf("Processed visual-only OSM context: %d buildings, %d road ways, %d land-use features.%n",
                    context.buildingCount(), context.roadWayCount(), context.landuseFeatureCount());
        }
    }

    private OsmDocument readOsm(Path input) throws IOException, XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty("javax.xml.stream.isSupportingExternalEntities", false);
        Map<String, OsmNode> nodes = new LinkedHashMap<>();
        Map<String, OsmWay> ways = new LinkedHashMap<>();
        Map<String, OsmRelation> relations = new LinkedHashMap<>();
        Bounds osmBounds = null;
        OsmNode currentNode = null;
        OsmWay currentWay = null;
        OsmRelation currentRelation = null;
        try (InputStream stream = Files.newInputStream(input)) {
            XMLStreamReader reader = factory.createXMLStreamReader(stream, "UTF-8");
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamReader.START_ELEMENT) {
                    String element = reader.getLocalName();
                    switch (element) {
                        case "bounds" -> osmBounds = new Bounds(
                                Double.parseDouble(attribute(reader, "minlon")),
                                Double.parseDouble(attribute(reader, "minlat")),
                                Double.parseDouble(attribute(reader, "maxlon")),
                                Double.parseDouble(attribute(reader, "maxlat")));
                        case "node" -> currentNode = new OsmNode(attribute(reader, "id"),
                                Double.parseDouble(attribute(reader, "lat")), Double.parseDouble(attribute(reader, "lon")));
                        case "way" -> currentWay = new OsmWay(attribute(reader, "id"));
                        case "relation" -> currentRelation = new OsmRelation(attribute(reader, "id"));
                        case "nd" -> { if (currentWay != null) currentWay.nodeIds.add(attribute(reader, "ref")); }
                        case "member" -> {
                            if (currentRelation != null) currentRelation.members.add(new RelationMember(
                                    attribute(reader, "type"), attribute(reader, "ref"), attribute(reader, "role")));
                        }
                        case "tag" -> {
                            String key = attribute(reader, "k");
                            String value = attribute(reader, "v");
                            if (currentNode != null) currentNode.tags.put(key, value);
                            else if (currentWay != null) currentWay.tags.put(key, value);
                            else if (currentRelation != null) currentRelation.tags.put(key, value);
                        }
                        default -> { }
                    }
                } else if (event == XMLStreamReader.END_ELEMENT) {
                    switch (reader.getLocalName()) {
                        case "node" -> { nodes.put(currentNode.id, currentNode); currentNode = null; }
                        case "way" -> { ways.put(currentWay.id, currentWay); currentWay = null; }
                        case "relation" -> { relations.put(currentRelation.id, currentRelation); currentRelation = null; }
                        default -> { }
                    }
                }
            }
            reader.close();
        }
        return new OsmDocument(nodes, ways, relations, osmBounds);
    }

    private BuildResult buildGraph(OsmDocument osm) {
        List<OsmWay> roadWays = new ArrayList<>();
        Map<String, Integer> excludedReasons = new LinkedHashMap<>();
        Map<String, Integer> excludedByType = new LinkedHashMap<>();
        Map<String, Integer> includedByType = new LinkedHashMap<>();
        for (OsmWay way : osm.ways().values()) {
            String highway = way.tags.get("highway");
            if (highway == null) continue;
            String reason = roadExclusionReason(way.tags);
            if (reason != null) {
                excludedReasons.merge(reason, 1, Integer::sum);
                excludedByType.merge(highway, 1, Integer::sum);
            } else {
                roadWays.add(way);
                includedByType.merge(highway, 1, Integer::sum);
            }
        }

        Map<String, Set<String>> waysByNode = new HashMap<>();
        for (OsmWay way : roadWays) {
            for (String nodeId : way.nodeIds) waysByNode.computeIfAbsent(nodeId, ignored -> new HashSet<>()).add(way.id);
        }
        List<Node> graphNodes = new ArrayList<>();
        List<Edge> edges = new ArrayList<>();
        List<RoadSegment> roadSegments = new ArrayList<>();
        Set<String> graphNodeIds = new LinkedHashSet<>();
        int zeroLengthSegmentsDropped = 0;

        for (OsmWay way : roadWays) {
            int segmentIndex = 0;
            List<Integer> splitIndices = new ArrayList<>();
            for (int i = 0; i < way.nodeIds.size(); i++) {
                String nodeId = way.nodeIds.get(i);
                if (i == 0 || i == way.nodeIds.size() - 1 || waysByNode.getOrDefault(nodeId, Set.of()).size() > 1) {
                    splitIndices.add(i);
                }
            }
            if (splitIndices.size() < 2) continue;
            for (int i = 0; i < splitIndices.size() - 1; i++) {
                int fromIndex = splitIndices.get(i);
                int toIndex = splitIndices.get(i + 1);
                if (fromIndex >= toIndex) continue;
                List<String> segmentNodeIds = way.nodeIds.subList(fromIndex, toIndex + 1);
                List<Coordinate> forwardGeometry = coordinates(segmentNodeIds, osm.nodes());
                if (forwardGeometry.size() < 2) continue;
                double distanceMeters = polylineLength(forwardGeometry);
                if (!Double.isFinite(distanceMeters) || distanceMeters <= 0) {
                    zeroLengthSegmentsDropped++;
                    continue;
                }
                String from = nodeId(segmentNodeIds.get(0));
                String to = nodeId(segmentNodeIds.get(segmentNodeIds.size() - 1));
                addGraphNode(from, osm, graphNodeIds, graphNodes);
                addGraphNode(to, osm, graphNodeIds, graphNodes);
                String physicalRoadId = "osm-way-" + way.id + "-segment-" + segmentIndex;
                String forwardId = physicalRoadId + "-forward";
                String reverseId = physicalRoadId + "-reverse";
                Speed speed = speed(way.tags);
                Direction direction = direction(way.tags);
                Edge canonical;
                if (direction == Direction.REVERSE_ONLY) {
                    List<Coordinate> reverseGeometry = reversed(forwardGeometry);
                    canonical = new Edge(reverseId, to, from, distanceMeters, speed.kph(), speed.source(),
                            way.tags.get("highway"), way.tags.get("name"), true, null, physicalRoadId,
                            reverseGeometry, way.id);
                    edges.add(canonical);
                    roadSegments.add(new RoadSegment(canonical, forwardGeometry));
                } else {
                    String pairedForward = direction == Direction.BIDIRECTIONAL ? reverseId : null;
                    canonical = new Edge(forwardId, from, to, distanceMeters, speed.kph(), speed.source(),
                            way.tags.get("highway"), way.tags.get("name"), direction == Direction.FORWARD_ONLY,
                            pairedForward, physicalRoadId, forwardGeometry, way.id);
                    edges.add(canonical);
                    if (direction == Direction.BIDIRECTIONAL) {
                        Edge reverse = new Edge(reverseId, to, from, distanceMeters, speed.kph(), speed.source(),
                                way.tags.get("highway"), way.tags.get("name"), false, forwardId, physicalRoadId,
                                reversed(forwardGeometry), way.id);
                        edges.add(reverse);
                    }
                    roadSegments.add(new RoadSegment(canonical, forwardGeometry));
                }
                segmentIndex++;
            }
        }
        Graph graph = new GraphBuilder(new GraphValidator()).build(graphNodes, edges);
        return new BuildResult(graph, List.copyOf(roadSegments), roadWays.size(), Map.copyOf(excludedReasons),
                Map.copyOf(excludedByType), Map.copyOf(includedByType), zeroLengthSegmentsDropped);
    }

    private String roadExclusionReason(Map<String, String> tags) {
        String highway = tags.get("highway");
        if (!DRIVABLE_ROAD_TYPES.contains(highway)) return "non-drivable-or-unsupported-highway";
        for (String key : List.of("access", "vehicle", "motor_vehicle", "motorcar")) {
            String value = tags.get(key);
            if (value != null && Set.of("no", "private", "permit", "agricultural", "forestry", "customers").contains(value.toLowerCase())) {
                return "restricted-" + key;
            }
        }
        return null;
    }

    private Direction direction(Map<String, String> tags) {
        String oneway = tags.get("oneway");
        if (oneway == null && "roundabout".equals(tags.get("junction"))) oneway = "yes";
        if ("-1".equals(oneway)) return Direction.REVERSE_ONLY;
        if (oneway != null && Set.of("yes", "true", "1").contains(oneway.toLowerCase())) return Direction.FORWARD_ONLY;
        return Direction.BIDIRECTIONAL;
    }

    private Speed speed(Map<String, String> tags) {
        Double tagged = parseSpeed(tags.get("maxspeed"));
        if (tagged != null && tagged > 0) return new Speed(tagged, "tagged");
        return new Speed(ASSUMED_SPEEDS_KPH.get(tags.get("highway")), "assumed");
    }

    private Double parseSpeed(String value) {
        if (value == null) return null;
        String first = value.split(";")[0].trim().toLowerCase();
        Matcher number = NUMBER.matcher(first);
        if (!number.find()) return null;
        double parsed = Double.parseDouble(number.group(1));
        if (first.contains("mph") || first.contains("mp/h")) parsed *= 1.609344;
        return Double.isFinite(parsed) && parsed > 0 ? parsed : null;
    }

    private List<Coordinate> coordinates(List<String> nodeIds, Map<String, OsmNode> nodes) {
        List<Coordinate> result = new ArrayList<>(nodeIds.size());
        for (String id : nodeIds) {
            OsmNode node = nodes.get(id);
            if (node == null) return List.of();
            result.add(new Coordinate(node.lon, node.lat));
        }
        return List.copyOf(result);
    }

    private double polylineLength(List<Coordinate> geometry) {
        double distance = 0;
        for (int i = 1; i < geometry.size(); i++) {
            Coordinate a = geometry.get(i - 1);
            Coordinate b = geometry.get(i);
            distance += GraphValidator.haversineMeters(a.latitude(), a.longitude(), b.latitude(), b.longitude());
        }
        return distance;
    }

    private List<Coordinate> reversed(List<Coordinate> geometry) {
        List<Coordinate> reverse = new ArrayList<>(geometry);
        Collections.reverse(reverse);
        return List.copyOf(reverse);
    }

    private void addGraphNode(String osmNodeId, OsmDocument osm, Set<String> seen, List<Node> output) {
        if (!seen.add(osmNodeId)) return;
        OsmNode node = osm.nodes().get(osmNodeId.substring("osm-node-".length()));
        output.add(new Node(osmNodeId, node.lat, node.lon, node.tags.get("name")));
    }

    private String nodeId(String osmNodeId) {
        return "osm-node-" + osmNodeId;
    }

    private List<GeoJsonFeature> buildRoadFeatures(List<RoadSegment> segments) {
        List<GeoJsonFeature> features = new ArrayList<>(segments.size());
        for (RoadSegment segment : segments) {
            Edge edge = segment.canonicalEdge();
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("edgeId", edge.id());
            properties.put("pairedEdgeId", edge.pairedEdgeId());
            properties.put("physicalRoadId", edge.physicalRoadId());
            properties.put("roadType", edge.roadType());
            properties.put("name", edge.name());
            properties.put("oneway", edge.oneway());
            properties.put("distanceMeters", edge.distanceMeters());
            properties.put("speedKph", edge.speedKph());
            properties.put("speedSource", edge.speedSource());
            properties.put("osmWayId", edge.osmWayId());
            features.add(new GeoJsonFeature("Feature", new GeoJsonGeometry("LineString", segment.displayGeometry()), properties));
        }
        return List.copyOf(features);
    }

    private BuildingResult buildBuildings(OsmDocument osm) {
        List<GeoJsonFeature> features = new ArrayList<>();
        int fallbackHeightCount = 0;
        for (OsmWay way : osm.ways().values()) {
            if (!way.tags.containsKey("building") || !isClosed(way.nodeIds)) continue;
            List<Coordinate> ring = coordinates(way.nodeIds, osm.nodes());
            if (ring.size() < 4) continue;
            Height height = height(way.id, way.tags);
            if ("fallback".equals(height.source())) fallbackHeightCount++;
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", "osm-way-" + way.id);
            properties.put("height", height.meters());
            properties.put("minHeight", minHeight(way.tags.get("min_height")));
            properties.put("heightSource", height.source());
            properties.put("name", way.tags.get("name"));
            properties.put("building", way.tags.get("building"));
            features.add(new GeoJsonFeature("Feature", new GeoJsonGeometry("Polygon", List.of(ring)), properties));
        }
        return new BuildingResult(List.copyOf(features), fallbackHeightCount);
    }

    private Height height(String osmWayId, Map<String, String> tags) {
        Double taggedHeight = parseMeters(tags.get("height"));
        if (taggedHeight != null && taggedHeight > 0) return new Height(taggedHeight, "osm-height");
        Double levels = parseMeters(tags.get("building:levels"));
        if (levels != null && levels > 0) return new Height(levels * 3.2, "osm-levels");
        int fallbackTenths = Math.floorMod(osmWayId.hashCode(), 101);
        return new Height(8 + fallbackTenths / 10.0, "fallback");
    }

    private double minHeight(String value) {
        Double parsed = parseMeters(value);
        return parsed == null || parsed < 0 ? 0 : parsed;
    }

    private Double parseMeters(String value) {
        if (value == null) return null;
        Matcher number = NUMBER.matcher(value.toLowerCase());
        if (!number.find()) return null;
        double parsed = Double.parseDouble(number.group(1));
        String lower = value.toLowerCase();
        if (lower.contains("ft") || lower.contains("feet") || lower.contains("'")) parsed *= 0.3048;
        return Double.isFinite(parsed) ? parsed : null;
    }

    private boolean isClosed(List<String> nodeIds) {
        return nodeIds.size() >= 4 && nodeIds.get(0).equals(nodeIds.get(nodeIds.size() - 1));
    }

    private List<PlaceRecord> buildPlaces(OsmDocument osm) {
        List<PlaceRecord> places = new ArrayList<>();
        for (OsmNode node : osm.nodes().values()) {
            String category = category(node.tags);
            if (category != null) places.add(new PlaceRecord("osm-node-" + node.id, node.tags.get("name"), category,
                    node.lat, node.lon, Map.copyOf(node.tags)));
        }
        for (OsmWay way : osm.ways().values()) {
            String category = category(way.tags);
            if (category == null) continue;
            List<Coordinate> geometry = coordinates(way.nodeIds, osm.nodes());
            if (geometry.isEmpty()) continue;
            Coordinate center = centroid(geometry);
            places.add(new PlaceRecord("osm-way-" + way.id, way.tags.get("name"), category,
                    center.latitude(), center.longitude(), Map.copyOf(way.tags)));
        }
        return List.copyOf(places);
    }

    private String category(Map<String, String> tags) {
        for (String key : List.of("amenity", "shop", "tourism", "leisure", "office")) {
            String value = tags.get(key);
            if (value != null && !value.isBlank()) return value;
        }
        return null;
    }

    private List<GeoJsonFeature> buildPlaceFeatures(List<PlaceRecord> places) {
        List<GeoJsonFeature> features = new ArrayList<>(places.size());
        for (PlaceRecord place : places) {
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", place.id());
            properties.put("name", place.name());
            properties.put("category", place.category());
            properties.put("tags", place.tags());
            features.add(new GeoJsonFeature("Feature", new GeoJsonGeometry("Point", new Coordinate(place.lon(), place.lat())), properties));
        }
        return List.copyOf(features);
    }

    private List<GeoJsonFeature> buildLanduse(OsmDocument osm) {
        List<GeoJsonFeature> features = new ArrayList<>();
        for (OsmWay way : osm.ways().values()) {
            if (!isLanduse(way.tags)) continue;
            List<Coordinate> geometry = coordinates(way.nodeIds, osm.nodes());
            if (geometry.size() < 2) continue;
            boolean polygon = isClosed(way.nodeIds) && geometry.size() >= 4;
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", "osm-way-" + way.id);
            properties.put("landuse", way.tags.get("landuse"));
            properties.put("leisure", way.tags.get("leisure"));
            properties.put("natural", way.tags.get("natural"));
            properties.put("waterway", way.tags.get("waterway"));
            properties.put("name", way.tags.get("name"));
            features.add(new GeoJsonFeature("Feature", new GeoJsonGeometry(polygon ? "Polygon" : "LineString",
                    polygon ? List.of(geometry) : geometry), properties));
        }
        return List.copyOf(features);
    }

    private boolean isLanduse(Map<String, String> tags) {
        if (tags.containsKey("landuse")) return true;
        String leisure = tags.get("leisure");
        if (leisure != null && Set.of("park", "nature_reserve", "recreation_ground", "forest").contains(leisure)) return true;
        String natural = tags.get("natural");
        if (natural != null && Set.of("water", "wetland", "wood", "scrub", "grassland").contains(natural)) return true;
        String waterway = tags.get("waterway");
        return waterway != null && Set.of("riverbank", "stream", "river", "canal", "drain").contains(waterway);
    }

    private Coordinate centroid(List<Coordinate> geometry) {
        int end = isClosedCoordinates(geometry) ? geometry.size() - 1 : geometry.size();
        double lon = 0;
        double lat = 0;
        for (int i = 0; i < end; i++) { lon += geometry.get(i).longitude(); lat += geometry.get(i).latitude(); }
        return new Coordinate(lon / end, lat / end);
    }

    private boolean isClosedCoordinates(List<Coordinate> geometry) {
        return geometry.size() > 2 && geometry.get(0).equals(geometry.get(geometry.size() - 1));
    }

    private Map<String, Object> buildMetadata(OsmDocument osm, Graph graph, BuildResult built, int roadFeatureCount,
                                               BuildingResult buildings, int placeCount, int landuseCount) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("datasetId", DATASET_ID);
        metadata.put("datasetName", DATASET_NAME);
        metadata.put("source", "OpenStreetMap official API map endpoint");
        metadata.put("sourceUrl", "https://api.openstreetmap.org/api/0.6/map?bbox=80.490,16.447,80.522,16.480");
        metadata.put("tagProcessingPolicy", "The bounded OSM map response retains source tags. Java evaluates highway, access, motor_vehicle, vehicle, oneway, junction, maxspeed, name, building, height, min_height, building:levels, amenity, shop, tourism, leisure, office and landuse where present.");
        metadata.put("retrievedAt", RETRIEVED_AT);
        metadata.put("attribution", ATTRIBUTION);
        metadata.put("license", "Open Database License (ODbL)");
        metadata.put("bounds", BOUNDS);
        metadata.put("preprocessingTool", PROCESSOR_VERSION);
        metadata.put("rawNodeCount", osm.nodes().size());
        metadata.put("rawWayCount", osm.ways().size());
        metadata.put("rawRelationCount", osm.relations().size());
        metadata.put("nodeCount", graph.nodes().size());
        metadata.put("directedEdgeCount", graph.edgesById().size());
        metadata.put("physicalRoadCount", roadFeatureCount);
        metadata.put("buildingCount", buildings.features().size());
        metadata.put("buildingFallbackHeightCount", buildings.fallbackHeightCount());
        metadata.put("placeCount", placeCount);
        metadata.put("landuseFeatureCount", landuseCount);
        metadata.put("includedRoadWayCount", built.includedRoadWayCount());
        metadata.put("excludedHighwayWayCountsByReason", built.excludedRoadWaysByReason());
        metadata.put("includedHighwayWayCountsByType", built.includedRoadWaysByType());
        metadata.put("excludedHighwayWayCountsByType", built.excludedRoadWaysByType());
        metadata.put("zeroLengthSegmentCountDropped", built.zeroLengthSegmentsDropped());
        Map<String, Integer> speedSourceCounts = new LinkedHashMap<>();
        graph.edgesById().values().forEach(edge -> speedSourceCounts.merge(edge.speedSource(), 1, Integer::sum));
        metadata.put("speedSourceCounts", speedSourceCounts);
        metadata.put("edgeDistancePolicy", "Sum of Haversine segment lengths along the directed OSM way geometry.");
        metadata.put("weaklyConnectedComponentSizes", weaklyConnectedComponentSizes(graph));
        metadata.put("haversineHeuristicSafe", graph.validation().haversineHeuristicSafe());
        metadata.put("supportedCostModes", supportedCostModes(graph));
        Coordinate buildingFocus = buildingFocus(buildings);
        metadata.put("mapFocus", Map.of("longitude", buildingFocus.longitude(), "latitude", buildingFocus.latitude(),
                "source", "Mean coordinate of imported OSM building footprint vertices"));
        metadata.put("closureDemoPair", findClosureDemoPair(graph, buildingFocus, built.roadSegments()));
        metadata.put("speedPolicy", Map.of("tagged", "Parsed OSM maxspeed value; mph converted to km/h",
                "assumed", ASSUMED_SPEEDS_KPH, "units", "km/h; assumed values are estimates, not measured traffic"));
        metadata.put("buildingHeightPolicy", Map.of("height", "Use OSM height tag when parseable",
                "levels", "Otherwise building:levels × 3.2 m", "fallback", "Deterministic display-only height from OSM way ID in [8, 18] m"));
        metadata.put("knownLimitations", List.of(
                "The project-selected bounding box is not an official campus boundary.",
                "OSM highway=track is included when no explicit access restriction is tagged; its surface and public access may vary.",
                "Road speed tags are sparse; assumed road-class speeds are estimates and never live traffic.",
                "POI ways are represented by a vertex-average point derived from their OSM geometry.",
                "Multipolygon relations in this extract describe administrative boundaries and are not rendered as campus buildings.",
                "Fallback building heights affect display only; they are not observed building measurements."));
        metadata.put("graphValidationWarnings", graph.validation().warnings());
        return metadata;
    }

    private List<String> supportedCostModes(Graph graph) {
        List<String> modes = new ArrayList<>(List.of("SHORTEST_DISTANCE"));
        boolean allSpeeds = graph.edgesById().values().stream().allMatch(edge -> edge.speedKph() != null && edge.speedKph() > 0);
        if (allSpeeds) modes.add("ESTIMATED_FASTEST");
        return List.copyOf(modes);
    }

    private List<Integer> weaklyConnectedComponentSizes(Graph graph) {
        Map<String, Set<String>> neighbors = new HashMap<>();
        for (String id : graph.nodes().keySet()) neighbors.put(id, new HashSet<>());
        graph.edgesById().values().forEach(edge -> {
            neighbors.get(edge.from()).add(edge.to());
            neighbors.get(edge.to()).add(edge.from());
        });
        Set<String> visited = new HashSet<>();
        List<Integer> sizes = new ArrayList<>();
        for (String nodeId : graph.nodes().keySet()) {
            if (!visited.add(nodeId)) continue;
            ArrayDeque<String> queue = new ArrayDeque<>();
            queue.add(nodeId);
            int size = 0;
            while (!queue.isEmpty()) {
                String current = queue.removeFirst();
                size++;
                for (String next : neighbors.get(current)) if (visited.add(next)) queue.addLast(next);
            }
            sizes.add(size);
        }
        sizes.sort(Comparator.reverseOrder());
        return List.copyOf(sizes);
    }

    private Coordinate buildingFocus(BuildingResult buildings) {
        double lon = 0;
        double lat = 0;
        int count = 0;
        for (GeoJsonFeature building : buildings.features()) {
            if (!(building.geometry().coordinates() instanceof List<?> polygons) || polygons.isEmpty()
                    || !(polygons.get(0) instanceof List<?> ring)) continue;
            for (Object point : ring) {
                if (!(point instanceof Coordinate coordinate)) continue;
                lon += coordinate.longitude();
                lat += coordinate.latitude();
                count++;
            }
        }
        if (count == 0) return new Coordinate((BOUNDS.west() + BOUNDS.east()) / 2,
                (BOUNDS.south() + BOUNDS.north()) / 2);
        return new Coordinate(lon / count, lat / count);
    }

    private Map<String, Object> findClosureDemoPair(Graph graph, Coordinate focus, List<RoadSegment> roadSegments) {
        double centerLon = focus.longitude();
        double centerLat = focus.latitude();
        Set<String> visibleRoadEdgeIds = roadSegments.stream().map(segment -> segment.canonicalEdge().id())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        List<Node> sources = graph.nodes().values().stream()
                .sorted(Comparator.<Node>comparingDouble(node -> GraphValidator.haversineMeters(centerLat, centerLon, node.lat(), node.lon()))
                        .thenComparing(Comparator.<Node>comparingInt(node -> graph.outgoingEdges(node.id()).size()).reversed())
                        .thenComparing(Node::id))
                .limit(120).toList();
        DijkstraAlgorithm dijkstra = new DijkstraAlgorithm();
        for (Node source : sources) {
            List<Node> destinations = graph.nodes().values().stream()
                    .filter(node -> !node.id().equals(source.id()))
                    .filter(node -> {
                        double directMeters = GraphValidator.haversineMeters(source.lat(), source.lon(), node.lat(), node.lon());
                        return directMeters >= 700 && directMeters <= 3_500;
                    })
                    .sorted(Comparator.<Node>comparingDouble(node -> GraphValidator.haversineMeters(source.lat(), source.lon(), node.lat(), node.lon()))
                            .thenComparing(Node::id))
                    .limit(36).toList();
            for (Node destination : destinations) {
                GraphManager originalManager = new GraphManager(graph);
                SearchResult original;
                try {
                    original = dijkstra.search(originalManager.snapshot(), source.id(), destination.id(), CostMode.SHORTEST_DISTANCE);
                } catch (RoutingException noPath) {
                    continue;
                }
                if (original.path().distanceMeters() < 1_800 || original.path().distanceMeters() > 3_500) continue;
                List<String> closureCandidates = new ArrayList<>(original.path().edgeIds());
                closureCandidates.sort(Comparator.<String>comparingDouble(edgeId -> graph.edgesById().get(edgeId).distanceMeters())
                        .reversed().thenComparing(Comparator.naturalOrder()));
                for (String edgeId : closureCandidates) {
                    GraphManager closedManager = new GraphManager(graph);
                    Edge edge = graph.edgesById().get(edgeId);
                    String mappedEdgeId = visibleRoadEdgeIds.contains(edgeId) ? edgeId
                            : edge.pairedEdgeId() != null && visibleRoadEdgeIds.contains(edge.pairedEdgeId()) ? edge.pairedEdgeId() : null;
                    if (mappedEdgeId == null) continue;
                    closedManager.closeEdge(edgeId, edge.pairedEdgeId() != null, null);
                    try {
                        SearchResult detour = dijkstra.search(closedManager.snapshot(), source.id(), destination.id(), CostMode.SHORTEST_DISTANCE);
                        if (!original.path().edgeIds().equals(detour.path().edgeIds())) {
                            return Map.of("available", true, "sourceNodeId", source.id(), "destinationNodeId", destination.id(),
                                    "closedEdgeId", mappedEdgeId);
                        }
                    } catch (RoutingException noDetour) {
                        // Try the next edge or candidate pair; the absence of an alternate is not fabricated away.
                    }
                }
            }
        }
        return Map.of("available", false, "reason", "No alternate route was found in the imported directed graph.");
    }

    private String attribute(XMLStreamReader reader, String name) {
        return reader.getAttributeValue(null, name);
    }

    private enum Direction { BIDIRECTIONAL, FORWARD_ONLY, REVERSE_ONLY }
    private record Speed(Double kph, String source) {}
    private record Height(double meters, String source) {}
    private record Bounds(double west, double south, double east, double north) {}
    private record RoadSegment(Edge canonicalEdge, List<Coordinate> displayGeometry) {}
    private record BuildResult(Graph graph, List<RoadSegment> roadSegments, int includedRoadWayCount,
                               Map<String, Integer> excludedRoadWaysByReason,
                               Map<String, Integer> excludedRoadWaysByType,
                               Map<String, Integer> includedRoadWaysByType, int zeroLengthSegmentsDropped) {}
    public record VisualContextDataset(Bounds bounds, int buildingCount, int roadWayCount,
                                       int landuseFeatureCount, Map<String, Object> metadata) {}
    private record BuildingResult(List<GeoJsonFeature> features, int fallbackHeightCount) {}
    private record OsmDocument(Map<String, OsmNode> nodes, Map<String, OsmWay> ways,
                               Map<String, OsmRelation> relations, Bounds bounds) {}
    private record PlaceRecord(String id, String name, String category, double lat, double lon, Map<String, String> tags) {}

    public record ProcessedDataset(Graph graph, Map<String, Object> metadata, GeoJsonFeatureCollection roads,
                                   GeoJsonFeatureCollection buildings, GeoJsonFeatureCollection places,
                                   GeoJsonFeatureCollection landuse) {}

    private static final class OsmNode {
        private final String id;
        private final double lat;
        private final double lon;
        private final Map<String, String> tags = new LinkedHashMap<>();
        private OsmNode(String id, double lat, double lon) { this.id = id; this.lat = lat; this.lon = lon; }
    }

    private static final class OsmWay {
        private final String id;
        private final List<String> nodeIds = new ArrayList<>();
        private final Map<String, String> tags = new LinkedHashMap<>();
        private OsmWay(String id) { this.id = id; }
    }

    private static final class OsmRelation {
        private final String id;
        private final List<RelationMember> members = new ArrayList<>();
        private final Map<String, String> tags = new LinkedHashMap<>();
        private OsmRelation(String id) { this.id = id; }
    }

    private record RelationMember(String type, String ref, String role) {}
}
