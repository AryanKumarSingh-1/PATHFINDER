package com.pathfinderx.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pathfinderx.algorithm.DijkstraAlgorithm;
import com.pathfinderx.algorithm.SearchResult;
import com.pathfinderx.graph.Graph;
import com.pathfinderx.graph.GraphBuilder;
import com.pathfinderx.graph.GraphLoader;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphValidator;
import com.pathfinderx.model.CostMode;
import com.pathfinderx.model.Edge;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OsmProcessedGraphTest {
    private static final Path PROCESSED = Path.of("data", "processed");
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void packagedOsmDatasetPassesGraphGeoJsonAndClosureDemoQualityGates() throws Exception {
        Graph graph = new GraphLoader(mapper, new GraphBuilder(new GraphValidator()))
                .load(PROCESSED.resolve("nodes.json"), PROCESSED.resolve("edges.json"));
        JsonNode metadata = mapper.readTree(PROCESSED.resolve("dataset-metadata.json").toFile());
        JsonNode roads = mapper.readTree(PROCESSED.resolve("roads.geojson").toFile());
        JsonNode buildings = mapper.readTree(PROCESSED.resolve("buildings.geojson").toFile());
        JsonNode places = mapper.readTree(PROCESSED.resolve("places.geojson").toFile());
        JsonNode landuse = mapper.readTree(PROCESSED.resolve("landuse.geojson").toFile());

        assertTrue(graph.validation().valid(), graph.validation().errors().toString());
        assertTrue(graph.validation().haversineHeuristicSafe());
        assertEquals(metadata.path("nodeCount").asInt(), graph.nodes().size());
        assertEquals(metadata.path("directedEdgeCount").asInt(), graph.edgesById().size());
        assertEquals(318, graph.nodes().size());
        assertEquals(792, graph.edgesById().size());
        assertEquals(397, roads.path("features").size());
        assertEquals(609, buildings.path("features").size());
        assertEquals(22, places.path("features").size());
        assertEquals(57, landuse.path("features").size());
        assertEquals("© OpenStreetMap contributors", metadata.path("attribution").asText());
        assertEquals("2026-11-11", metadata.path("retrievedAt").asText());
        assertEquals(318, componentTotal(metadata.path("weaklyConnectedComponentSizes")));
        assertTrue(metadata.path("speedSourceCounts").path("assumed").asInt() > 0);

        for (JsonNode feature : roads.path("features")) {
            String edgeId = feature.path("properties").path("edgeId").asText();
            Edge edge = graph.edgesById().get(edgeId);
            assertNotNull(edge, "road feature references missing graph edge " + edgeId);
            assertEquals(edge.physicalRoadId(), feature.path("properties").path("physicalRoadId").asText());
            String pairedId = feature.path("properties").path("pairedEdgeId").isNull()
                    ? null : feature.path("properties").path("pairedEdgeId").asText();
            assertEquals(edge.pairedEdgeId(), pairedId);
            assertRoadGeometryMatchesEdge(feature.path("geometry").path("coordinates"), edge);
        }
        for (JsonNode feature : buildings.path("features")) {
            assertTrue(feature.path("properties").path("height").asDouble() > 0);
            assertTrue(List.of("osm-height", "osm-levels", "fallback")
                    .contains(feature.path("properties").path("heightSource").asText()));
            assertTrue(feature.path("properties").has("minHeight"));
        }
        assertTrue(places.path("features").findValuesAsText("category").contains("university"));

        JsonNode demo = metadata.path("closureDemoPair");
        assertTrue(demo.path("available").asBoolean(true));
        String source = demo.path("sourceNodeId").asText();
        String destination = demo.path("destinationNodeId").asText();
        String closeEdgeId = demo.path("closedEdgeId").asText();
        DijkstraAlgorithm dijkstra = new DijkstraAlgorithm();
        GraphManager manager = new GraphManager(graph);
        SearchResult original = dijkstra.search(manager.snapshot(), source, destination, CostMode.SHORTEST_DISTANCE);
        manager.closeEdge(closeEdgeId, graph.edgesById().get(closeEdgeId).pairedEdgeId() != null, null);
        SearchResult detour = dijkstra.search(manager.snapshot(), source, destination, CostMode.SHORTEST_DISTANCE);
        assertFalse(original.path().edgeIds().equals(detour.path().edgeIds()));
    }

    private int componentTotal(JsonNode sizes) {
        int total = 0;
        for (JsonNode size : sizes) total += size.asInt();
        return total;
    }

    private void assertRoadGeometryMatchesEdge(JsonNode coordinates, Edge edge) {
        assertTrue(coordinates.isArray());
        assertTrue(coordinates.size() >= 2);
        JsonNode first = coordinates.get(0);
        JsonNode last = coordinates.get(coordinates.size() - 1);
        var geometry = edge.geometry();
        boolean sameDirection = samePosition(first, geometry.get(0).longitude(), geometry.get(0).latitude())
                && samePosition(last, geometry.get(geometry.size() - 1).longitude(), geometry.get(geometry.size() - 1).latitude());
        boolean reverseDirection = samePosition(first, geometry.get(geometry.size() - 1).longitude(), geometry.get(geometry.size() - 1).latitude())
                && samePosition(last, geometry.get(0).longitude(), geometry.get(0).latitude());
        assertTrue(sameDirection || reverseDirection, "road GeoJSON geometry differs from edge " + edge.id());
    }

    private boolean samePosition(JsonNode coordinate, double longitude, double latitude) {
        return Math.abs(coordinate.get(0).asDouble() - longitude) < 1e-9
                && Math.abs(coordinate.get(1).asDouble() - latitude) < 1e-9;
    }
}
