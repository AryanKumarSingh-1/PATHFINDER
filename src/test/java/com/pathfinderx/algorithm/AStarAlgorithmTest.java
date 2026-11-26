package com.pathfinderx.algorithm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pathfinderx.graph.Graph;
import com.pathfinderx.graph.GraphBuilder;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphLoader;
import com.pathfinderx.graph.GraphValidator;
import com.pathfinderx.graph.GraphValidationResult;
import com.pathfinderx.model.Coordinate;
import com.pathfinderx.model.CostMode;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AStarAlgorithmTest {
    private static final Path FIXTURES = Path.of("data", "fixtures");
    private final DijkstraAlgorithm dijkstra = new DijkstraAlgorithm();
    private final AStarAlgorithm aStar = new AStarAlgorithm();

    private Graph fixtureGraph() throws Exception {
        return new GraphLoader(new ObjectMapper(), new GraphBuilder(new GraphValidator()))
                .load(FIXTURES.resolve("test-nodes.json"), FIXTURES.resolve("test-edges.json"));
    }

    @Test
    void haversineAStarMatchesDijkstraForDistanceAndFastestModes() throws Exception {
        GraphManager manager = new GraphManager(fixtureGraph());
        var snapshot = manager.snapshot();

        SearchResult dijkstraDistance = dijkstra.search(snapshot, "test-a", "test-d", CostMode.SHORTEST_DISTANCE);
        SearchResult aStarDistance = aStar.search(snapshot, "test-a", "test-d", CostMode.SHORTEST_DISTANCE);
        SearchResult dijkstraFastest = dijkstra.search(snapshot, "test-a", "test-d", CostMode.ESTIMATED_FASTEST);
        SearchResult aStarFastest = aStar.search(snapshot, "test-a", "test-d", CostMode.ESTIMATED_FASTEST);

        assertEquals("HAVERSINE", aStarDistance.heuristicMode());
        assertEquals("HAVERSINE", aStarFastest.heuristicMode());
        assertEquals(dijkstraDistance.cost(), aStarDistance.cost(), 1e-9);
        assertEquals(dijkstraFastest.cost(), aStarFastest.cost(), 1e-9);
        assertEquals("METRES", aStarDistance.costUnit());
        assertEquals("SECONDS", aStarFastest.costUnit());
    }

    @Test
    void haversineEstimateDoesNotExceedOptimalFixtureDistanceToGoal() throws Exception {
        Graph graph = fixtureGraph();
        var snapshot = new GraphManager(graph).snapshot();
        Heuristic heuristic = new Heuristic();
        Heuristic.Profile profile = heuristic.assess(snapshot, CostMode.SHORTEST_DISTANCE);
        Node goal = graph.nodes().get("test-d");

        for (Node node : graph.nodes().values()) {
            double estimate = heuristic.estimate(node, goal, CostMode.SHORTEST_DISTANCE, profile);
            double optimal = dijkstra.search(snapshot, node.id(), goal.id(), CostMode.SHORTEST_DISTANCE).cost();
            assertTrue(estimate <= optimal + 0.5, node.id() + " heuristic exceeded the known shortest cost");
        }
    }

    @Test
    void unsafeGraphUsesZeroFallbackAndStillMatchesDijkstra() {
        Node start = new Node("start", 0, 0, null);
        Node goal = new Node("goal", 0, 0.001, null);
        Edge edge = new Edge("edge", "start", "goal", 10, 30.0, "assumed", "residential", null,
                true, null, "road", List.of(new Coordinate(0, 0), new Coordinate(0.001, 0)), null);
        Graph graph = new GraphBuilder(new GraphValidator()).build(List.of(start, goal), List.of(edge));
        var snapshot = new GraphManager(graph).snapshot();

        SearchResult dijkstraResult = dijkstra.search(snapshot, "start", "goal", CostMode.SHORTEST_DISTANCE);
        SearchResult aStarResult = aStar.search(snapshot, "start", "goal", CostMode.SHORTEST_DISTANCE);

        assertFalse(graph.validation().haversineHeuristicSafe());
        assertEquals("ZERO_FALLBACK", aStarResult.heuristicMode());
        assertEquals(dijkstraResult.cost(), aStarResult.cost(), 1e-9);
    }

    @Test
    void fastestModeRejectsAnyTraversableEdgeWithoutSpeedData() throws Exception {
        Graph graph = fixtureGraph();
        List<Edge> incomplete = graph.edgesById().values().stream().map(edge -> edge.id().equals("test-bc")
                ? new Edge(edge.id(), edge.from(), edge.to(), edge.distanceMeters(), null, null, edge.roadType(),
                edge.name(), edge.oneway(), edge.pairedEdgeId(), edge.physicalRoadId(), edge.geometry(), edge.osmWayId())
                : edge).toList();
        Graph incompleteGraph = new GraphBuilder(new GraphValidator()).build(List.copyOf(graph.nodes().values()), incomplete);

        RoutingException failure = assertThrows(RoutingException.class,
                () -> aStar.search(new GraphManager(incompleteGraph).snapshot(), "test-a", "test-d", CostMode.ESTIMATED_FASTEST));
        assertEquals("FASTEST_MODE_UNAVAILABLE", failure.code());
    }
}
