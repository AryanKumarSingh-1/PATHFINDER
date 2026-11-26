package com.pathfinderx.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pathfinderx.data.GeoJsonFeatureCollection;
import com.pathfinderx.graph.Graph;
import com.pathfinderx.graph.GraphBuilder;
import com.pathfinderx.graph.GraphLoader;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphValidator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Loads only the generated, validated OSM dataset; the synthetic fixture is never a runtime fallback. */
public final class DatasetBootstrap {
    private static final TypeReference<Map<String, Object>> METADATA_TYPE = new TypeReference<>() {};

    private DatasetBootstrap() {}

    public static DatasetContext load(Path processedDirectory) throws IOException {
        Path nodes = processedDirectory.resolve("nodes.json");
        Path edges = processedDirectory.resolve("edges.json");
        Path metadataPath = processedDirectory.resolve("dataset-metadata.json");
        Path roadsPath = processedDirectory.resolve("roads.geojson");
        Path buildingsPath = processedDirectory.resolve("buildings.geojson");
        Path placesPath = processedDirectory.resolve("places.geojson");
        Path landusePath = processedDirectory.resolve("landuse.geojson");
        for (Path required : new Path[]{nodes, edges, metadataPath, roadsPath, buildingsPath, placesPath, landusePath}) {
            if (!Files.isRegularFile(required)) throw new IOException("Required OSM dataset file is missing: " + required.toAbsolutePath());
        }

        ObjectMapper mapper = new ObjectMapper();
        Graph graph = new GraphLoader(mapper, new GraphBuilder(new GraphValidator())).load(nodes, edges);
        Map<String, Object> metadata = mapper.readValue(metadataPath.toFile(), METADATA_TYPE);
        Object rawDatasetId = metadata.get("datasetId");
        if (!(rawDatasetId instanceof String datasetId) || datasetId.isBlank()) {
            throw new IOException("dataset-metadata.json must contain a non-empty datasetId.");
        }
        JsonNode roads = mapper.readTree(roadsPath.toFile());
        JsonNode buildings = mapper.readTree(buildingsPath.toFile());
        JsonNode places = mapper.readTree(placesPath.toFile());
        JsonNode landuse = mapper.readTree(landusePath.toFile());
        validateCollection(roads, "roads.geojson");
        validateCollection(buildings, "buildings.geojson");
        validateCollection(places, "places.geojson");
        validateCollection(landuse, "landuse.geojson");

        return new DatasetContext(new GraphManager(graph), datasetId, metadata,
                mapper.treeToValue(roads, GeoJsonFeatureCollection.class),
                mapper.treeToValue(buildings, GeoJsonFeatureCollection.class),
                mapper.treeToValue(places, GeoJsonFeatureCollection.class),
                mapper.treeToValue(landuse, GeoJsonFeatureCollection.class));
    }

    private static void validateCollection(JsonNode node, String filename) throws IOException {
        if (!"FeatureCollection".equals(node.path("type").asText()) || !node.path("features").isArray()) {
            throw new IOException(filename + " must be a GeoJSON FeatureCollection with a features array.");
        }
    }
}
