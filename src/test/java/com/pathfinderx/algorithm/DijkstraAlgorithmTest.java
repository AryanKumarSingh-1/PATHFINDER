package com.pathfinderx.algorithm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pathfinderx.graph.Graph;
import com.pathfinderx.graph.GraphBuilder;
import com.pathfinderx.graph.GraphLoader;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphValidator;
import com.pathfinderx.model.CostMode;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DijkstraAlgorithmTest {
    private static final Path FIXTURES = Path.of("data", "fixtures");
    private final DijkstraAlgorithm dijkstra = new DijkstraAlgorithm();

    private Graph fixtureGraph() throws Exception {
        return new GraphLoader(new ObjectMapper(), new GraphBuilder(new GraphValidator()))
                .load(FIXTURES.resolve("test-nodes.json"), FIXTURES.resolve("test-edges.json"));
    }

    @Test
    void returnsDeterministicShortestPathAndOrientedGeometryForEqualCostAlternatives() throws Exception {
        Graph graph = fixtureGraph();

        var snapshot = new GraphManager(graph).snapshot();
        SearchResult first = dijkstra.search(snapshot, "test-a", "test-d", CostMode.SHORTEST_DISTANCE);
        SearchResult second = dijkstra.search(snapshot, "test-a", "test-d", CostMode.SHORTEST_DISTANCE);

        assertEquals(List.of("test-a", "test-b", "test-d"), first.path().nodeIds());
        assertEquals(List.of("test-ab", "test-bd"), first.path().edgeIds());
        assertEquals(first.path().edgeIds(), second.path().edgeIds());
        assertEquals(240, first.cost(), 1e-9);
        assertEquals("METRES", first.costUnit());
        assertEquals(240, first.path().distanceMeters(), 1e-9);
        assertEquals(28.8, first.path().estimatedSeconds(), 1e-9);
        assertEquals(List.of("test-a", "test-b", "test-d"), first.path().coordinates().stream()
                .map(point -> graph.nodes().values().stream()
                        .filter(node -> node.lon() == point.longitude() && node.lat() == point.latitude())
                        .findFirst().orElseThrow().id())
                .toList());
        assertTrue(first.metrics().exploredNodeCount() > 0);
        assertEquals(first.metrics().exploredNodeCount(), first.metrics().settledNodeCount());
        assertTrue(first.metrics().relaxationCount() > 0);
        assertTrue(first.metrics().queuePushCount() >= first.metrics().settledNodeCount());
        assertTrue(first.metrics().executionTimeNanos() >= 0);
        assertEquals("DIJKSTRA", first.algorithm());
        assertEquals(CostMode.SHORTEST_DISTANCE, first.costMode());
        assertEquals("ASSUMED", first.timeSource());
        assertEquals(null, first.heuristicMode());
    }

    @Test
    void sourceEqualToDestinationReturnsZeroCostZeroLengthPath() throws Exception {
        SearchResult result = dijkstra.search(new GraphManager(fixtureGraph()).snapshot(), "test-a", "test-a", CostMode.SHORTEST_DISTANCE);

        assertEquals(List.of("test-a"), result.path().nodeIds());
        assertTrue(result.path().edgeIds().isEmpty());
        assertEquals(0, result.cost(), 0);
        assertEquals(0, result.path().distanceMeters(), 0);
        assertEquals(2, result.path().coordinates().size());
    }

    @Test
    void reportsUnreachableDestination() throws Exception {
        Graph base = fixtureGraph();
        List<Node> nodes = new ArrayList<>(base.nodes().values());
        nodes.add(new Node("isolated", 16.452, 80.502, "Isolated test node"));
        Graph graph = new GraphBuilder(new GraphValidator()).build(nodes, List.copyOf(base.edgesById().values()));

        RoutingException failure = assertThrows(RoutingException.class,
                () -> dijkstra.search(new GraphManager(graph).snapshot(), "test-a", "isolated", CostMode.SHORTEST_DISTANCE));
        assertEquals("NO_ROUTE", failure.code());
    }

    @Test
    void respectsDirectedOneWayEdges() throws Exception {
        Graph graph = fixtureGraph();

        var snapshot = new GraphManager(graph).snapshot();
        SearchResult forward = dijkstra.search(snapshot, "test-b", "test-c", CostMode.SHORTEST_DISTANCE);
        SearchResult reverse = dijkstra.search(snapshot, "test-c", "test-b", CostMode.SHORTEST_DISTANCE);

        assertEquals(List.of("test-bc"), forward.path().edgeIds());
        assertFalse(reverse.path().edgeIds().contains("test-bc"));
        assertEquals(List.of("test-c", "test-a", "test-b"), reverse.path().nodeIds());
    }

    @Test
    void skipsRuntimeClosedEdgesWithoutChangingTheImmutableGraph() throws Exception {
        Graph graph = fixtureGraph();
        GraphManager manager = new GraphManager(graph);
        manager.closeEdge("test-ab", false, null);

        SearchResult result = dijkstra.search(manager.snapshot(), "test-a", "test-d", CostMode.SHORTEST_DISTANCE);

        assertFalse(result.path().edgeIds().contains("test-ab"));
        assertTrue(result.path().edgeIds().contains("test-ac"));
        assertTrue(graph.edgesById().containsKey("test-ab"));
        assertEquals(9, graph.edgesById().size());
    }

    @Test
    void estimatedFastestUsesOnlyPresentSpeedInputs() throws Exception {
        Graph graph = fixtureGraph();
        SearchResult result = dijkstra.search(new GraphManager(graph).snapshot(), "test-a", "test-d", CostMode.ESTIMATED_FASTEST);

        assertEquals("SECONDS", result.costUnit());
        assertEquals(result.cost(), result.path().estimatedSeconds(), 1e-9);
        assertEquals("ASSUMED", result.timeSource());

        List<Edge> missingOneSpeed = graph.edgesById().values().stream().map(edge -> edge.id().equals("test-bc")
                ? new Edge(edge.id(), edge.from(), edge.to(), edge.distanceMeters(), null, null, edge.roadType(),
                edge.name(), edge.oneway(), edge.pairedEdgeId(), edge.physicalRoadId(), edge.geometry(), edge.osmWayId())
                : edge).toList();
        Graph incompleteSpeedGraph = new GraphBuilder(new GraphValidator()).build(
                List.copyOf(graph.nodes().values()), missingOneSpeed);

        RoutingException failure = assertThrows(RoutingException.class,
                () -> dijkstra.search(new GraphManager(incompleteSpeedGraph).snapshot(), "test-a", "test-d", CostMode.ESTIMATED_FASTEST));
        assertEquals("FASTEST_MODE_UNAVAILABLE", failure.code());
    }
}
