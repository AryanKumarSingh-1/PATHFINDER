package com.pathfinderx;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pathfinderx.data.OsmDataProcessor;
import com.pathfinderx.graph.Graph;
import com.pathfinderx.graph.GraphBuilder;
import com.pathfinderx.graph.GraphLoader;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphValidator;
import com.pathfinderx.config.DatasetBootstrap;
import com.pathfinderx.config.DatasetContext;
import io.javalin.Javalin;
import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiIntegrationTest {
    private static final String SYNTHETIC_DATASET_ID = "synthetic-test-fixture";
    private final ObjectMapper mapper = new ObjectMapper();

    private Graph fixtureGraph() throws Exception {
        return new GraphLoader(mapper, new GraphBuilder(new GraphValidator()))
                .load(Path.of("data", "fixtures", "test-nodes.json"), Path.of("data", "fixtures", "test-edges.json"));
    }

    @Test
    void routeEndpointReturnsJavaRouteUsingFrozenFieldNames() throws Exception {
        withServer(new GraphManager(fixtureGraph()), SYNTHETIC_DATASET_ID, (port) -> {
            HttpResponse<String> response = post(port, "/api/route",
                    "{\"sourceNodeId\":\"test-a\",\"destinationNodeId\":\"test-d\",\"algorithm\":\"DIJKSTRA\",\"costMode\":\"SHORTEST_DISTANCE\"}");
            assertEquals(200, response.statusCode());
            JsonNode json = mapper.readTree(response.body());
            assertEquals("DIJKSTRA", json.path("algorithm").asText());
            assertEquals("SHORTEST_DISTANCE", json.path("costMode").asText());
            assertEquals("test-a", json.path("sourceNodeId").asText());
            assertEquals("test-d", json.path("destinationNodeId").asText());
            assertEquals(240, json.path("distanceMeters").asDouble(), 1e-9);
            assertEquals("METRES", json.path("costUnit").asText());
            assertEquals(SYNTHETIC_DATASET_ID, json.path("datasetId").asText());
            assertEquals(1, json.path("graphVersion").asLong());
            assertEquals("LineString", json.path("geometry").path("type").asText());
            assertTrue(json.path("geometry").path("coordinates").isArray());
            assertTrue(json.has("exploredNodeCount"));
            assertTrue(json.has("settledNodeCount"));
            assertTrue(json.has("relaxationCount"));
            assertTrue(json.has("queuePushCount"));
            assertTrue(json.has("executionTimeNanos"));
            assertTrue(json.path("heuristicMode").isNull());
            assertFalse(json.has("closedEdgeIds"));
        });
    }

    @Test
    void snapEndpointReturnsNearestJavaNodeAndVersion() throws Exception {
        withServer(new GraphManager(fixtureGraph()), SYNTHETIC_DATASET_ID, (port) -> {
            HttpResponse<String> response = post(port, "/api/snap", "{\"lat\":16.45001,\"lon\":80.50001}");
            assertEquals(200, response.statusCode());
            JsonNode json = mapper.readTree(response.body());
            assertEquals("test-a", json.path("nodeId").asText());
            assertEquals("test-a", json.path("node").path("id").asText());
            assertEquals(16.45, json.path("node").path("lat").asDouble(), 1e-9);
            assertTrue(json.path("snapDistanceMeters").asDouble() < 2);
            assertEquals(1, json.path("graphVersion").asLong());
        });
    }

    @Test
    void healthAndErrorBodiesRemainHonestForFixtureAndUnavailableRuntime() throws Exception {
        withServer(new GraphManager(fixtureGraph()), SYNTHETIC_DATASET_ID, (port) -> {
            HttpResponse<String> health = HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri(port, "/api/health")).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, health.statusCode());
            JsonNode healthJson = mapper.readTree(health.body());
            assertTrue(healthJson.path("datasetLoaded").asBoolean());
            assertEquals(SYNTHETIC_DATASET_ID, healthJson.path("datasetId").asText());

            HttpResponse<String> malformed = post(port, "/api/route", "{\"algorithm\":\"EUCLIDEAN\"}");
            assertEquals(400, malformed.statusCode());
            assertEquals("INVALID_REQUEST", mapper.readTree(malformed.body()).path("error").path("code").asText());
        });

        withServer(null, null, (port) -> {
            HttpResponse<String> route = post(port, "/api/route",
                    "{\"sourceNodeId\":\"test-a\",\"destinationNodeId\":\"test-d\",\"algorithm\":\"DIJKSTRA\",\"costMode\":\"SHORTEST_DISTANCE\"}");
            assertEquals(503, route.statusCode());
            assertEquals("DATASET_UNAVAILABLE", mapper.readTree(route.body()).path("error").path("code").asText());
        });
    }

    @Test
    void realOsmMetadataEdgeAndMapEndpointsUseLoadedDatasetAndCurrentVersion() throws Exception {
        DatasetContext dataset = DatasetBootstrap.load(Path.of("data", "processed"));
        String edgeId = dataset.graphManager().snapshot().graph().edgesById().keySet().iterator().next();
        withContextServer(dataset, (port) -> {
            JsonNode health = get(port, "/api/health");
            assertEquals("ok", health.path("status").asText());
            assertEquals(OsmDataProcessor.DATASET_ID, health.path("datasetId").asText());
            assertEquals(318, health.path("nodeCount").asInt());
            assertEquals(792, health.path("directedEdgeCount").asInt());

            JsonNode graph = get(port, "/api/graph");
            assertEquals("OpenStreetMap", graph.path("source").asText());
            assertEquals(397, graph.path("physicalRoadCount").asInt());
            assertEquals("SHORTEST_DISTANCE", graph.path("supportedCostModes").get(0).asText());

            JsonNode edge = get(port, "/api/graph/edges/" + edgeId);
            assertEquals(edgeId, edge.path("id").asText());
            assertFalse(edge.path("closed").asBoolean());
            assertEquals(1, edge.path("graphVersion").asLong());

            for (String path : List.of("/api/map/roads", "/api/map/buildings", "/api/map/places")) {
                HttpResponse<String> response = getResponse(port, path);
                assertEquals(200, response.statusCode());
                JsonNode collection = mapper.readTree(response.body());
                assertEquals("FeatureCollection", collection.path("type").asText());
                assertEquals(OsmDataProcessor.DATASET_ID, collection.path("datasetId").asText());
                assertEquals(1, collection.path("graphVersion").asLong());
            }

            String routeEdgeId = edgeId;
            HttpResponse<String> corridor = post(port, "/api/map/places/near-route",
                    "{\"edgeIds\":[\"" + routeEdgeId + "\"],\"radiusMeters\":250}");
            assertEquals(200, corridor.statusCode());
            JsonNode corridorJson = mapper.readTree(corridor.body());
            assertEquals("FeatureCollection", corridorJson.path("type").asText());
            assertEquals(250, corridorJson.path("radiusMeters").asDouble(), 1e-9);
            assertEquals(corridorJson.path("features").size(), corridorJson.path("matchedPlaceCount").asInt());
            assertEquals(OsmDataProcessor.DATASET_ID, corridorJson.path("datasetId").asText());
            assertEquals(1, corridorJson.path("graphVersion").asLong());

            HttpResponse<String> invalidRadius = post(port, "/api/map/places/near-route",
                    "{\"edgeIds\":[\"" + routeEdgeId + "\"],\"radiusMeters\":1001}");
            assertEquals(400, invalidRadius.statusCode());
            assertEquals("INVALID_REQUEST", mapper.readTree(invalidRadius.body()).path("error").path("code").asText());

            HttpResponse<String> unknownEdge = post(port, "/api/map/places/near-route",
                    "{\"edgeIds\":[\"unknown-edge\"],\"radiusMeters\":250}");
            assertEquals(404, unknownEdge.statusCode());
            assertEquals("EDGE_NOT_FOUND", mapper.readTree(unknownEdge.body()).path("error").path("code").asText());
        });
    }

    @Test
    void realOsmComparisonAndClosureEndpointsUseOneSnapshotAndReroute() throws Exception {
        DatasetContext dataset = DatasetBootstrap.load(Path.of("data", "processed"));
        JsonNode metadata = mapper.readTree(Path.of("data", "processed", "dataset-metadata.json").toFile());
        String source = metadata.path("closureDemoPair").path("sourceNodeId").asText();
        String destination = metadata.path("closureDemoPair").path("destinationNodeId").asText();
        String closedEdge = metadata.path("closureDemoPair").path("closedEdgeId").asText();
        withContextServer(dataset, (port) -> {
            String routeRequest = "{\"sourceNodeId\":\"" + source + "\",\"destinationNodeId\":\"" + destination
                    + "\",\"algorithm\":\"DIJKSTRA\",\"costMode\":\"SHORTEST_DISTANCE\"}";
            JsonNode original = mapper.readTree(post(port, "/api/route", routeRequest).body());

            JsonNode comparison = mapper.readTree(post(port, "/api/compare", "{\"sourceNodeId\":\"" + source
                    + "\",\"destinationNodeId\":\"" + destination + "\",\"costMode\":\"SHORTEST_DISTANCE\"}").body());
            assertEquals(2, comparison.path("warmupRuns").asInt());
            assertEquals(7, comparison.path("measuredRuns").asInt());
            assertTrue(comparison.path("sameOptimalCost").asBoolean());
            assertEquals(1, comparison.path("graphVersion").asLong());
            assertEquals("DIJKSTRA", comparison.path("dijkstra").path("route").path("algorithm").asText());
            assertEquals("ASTAR", comparison.path("astar").path("route").path("algorithm").asText());

            JsonNode edge = get(port, "/api/graph/edges/" + closedEdge);
            JsonNode closure = mapper.readTree(post(port, "/api/simulation/closures", "{\"edgeId\":\"" + closedEdge
                    + "\",\"closePairedDirection\":true,\"expectedGraphVersion\":1}").body());
            assertEquals(2, closure.path("graphVersion").asLong());
            assertTrue(closure.path("closedEdgeIds").size() >= 1);
            assertTrue(edge.path("graphVersion").asLong() == 1);

            JsonNode detour = mapper.readTree(post(port, "/api/route", routeRequest).body());
            assertEquals(2, detour.path("graphVersion").asLong());
            assertFalse(original.path("edgeIds").equals(detour.path("edgeIds")));
            JsonNode current = get(port, "/api/simulation/closures");
            assertTrue(current.path("closedEdgeIds").size() >= 1);

            JsonNode repeated = mapper.readTree(post(port, "/api/simulation/closures", "{\"edgeId\":\"" + closedEdge
                    + "\",\"closePairedDirection\":true,\"expectedGraphVersion\":2}").body());
            assertEquals(2, repeated.path("graphVersion").asLong(), "Repeated closure must be idempotent");
            assertEquals(0, repeated.path("closedNow").size());

            HttpResponse<String> stale = post(port, "/api/simulation/reset", "{\"expectedGraphVersion\":1}");
            assertEquals(409, stale.statusCode());
            assertEquals("GRAPH_VERSION_CONFLICT", mapper.readTree(stale.body()).path("error").path("code").asText());

            JsonNode reset = mapper.readTree(post(port, "/api/simulation/reset", "{\"expectedGraphVersion\":2}").body());
            assertEquals(3, reset.path("graphVersion").asLong());
            assertTrue(reset.path("reset").asBoolean());
            assertEquals(0, reset.path("closedEdgeIds").size());
        });
    }

    private HttpResponse<String> post(int port, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(port, path)).timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(int port, String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private JsonNode get(int port, String path) throws Exception {
        return mapper.readTree(getResponse(port, path).body());
    }

    private HttpResponse<String> getResponse(int port, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(port, path)).timeout(Duration.ofSeconds(5)).GET().build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void withServer(GraphManager graphManager, String datasetId, ServerAction action) throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        Javalin app = Main.createApp(graphManager, datasetId);
        try {
            app.start("127.0.0.1", port);
            action.run(port);
        } finally {
            app.stop();
        }
    }

    private void withContextServer(DatasetContext dataset, ServerAction action) throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        Javalin app = Main.createApp(dataset);
        try {
            app.start("127.0.0.1", port);
            action.run(port);
        } finally {
            app.stop();
        }
    }

    @FunctionalInterface
    private interface ServerAction { void run(int port) throws Exception; }
}
