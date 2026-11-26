package com.pathfinderx.graph;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphLoaderTest {
    private static final Path FIXTURES = Path.of("data", "fixtures");

    private GraphLoader loader() {
        return new GraphLoader(new ObjectMapper(), new GraphBuilder(new GraphValidator()));
    }

    @Test
    void loadsLabeledFixtureIntoDirectedImmutableAdjacency() throws Exception {
        Graph graph = loader().load(FIXTURES.resolve("test-nodes.json"), FIXTURES.resolve("test-edges.json"));

        assertEquals(4, graph.nodes().size());
        assertEquals(9, graph.edgesById().size());
        assertEquals(3, graph.outgoingEdges("test-b").size());
        assertTrue(graph.outgoingEdges("test-b").stream().anyMatch(edge -> edge.id().equals("test-bc")));
        assertFalse(graph.outgoingEdges("test-c").stream().anyMatch(edge -> edge.id().equals("test-bc")));
        assertTrue(graph.validation().valid());
        assertTrue(graph.validation().haversineHeuristicSafe());
        assertEquals(2, graph.edgesById().get("test-ab").geometry().size());
        assertEquals(80.501, graph.edgesById().get("test-ab").geometry().get(1).longitude(), 1e-9);
        assertThrows(UnsupportedOperationException.class, () -> graph.nodes().clear());
        assertThrows(UnsupportedOperationException.class, () -> graph.outgoingEdges("test-a").clear());
    }

    @Test
    void rejectsAnEdgeWhoseEndpointIsMissing() throws Exception {
        Graph graph = loader().load(FIXTURES.resolve("test-nodes.json"), FIXTURES.resolve("test-edges.json"));
        List<Node> nodes = List.copyOf(graph.nodes().values());
        List<Edge> edges = graph.edgesById().values().stream().map(edge -> {
            if (!edge.id().equals("test-ab")) return edge;
            return new Edge(edge.id(), "missing-node", edge.to(), edge.distanceMeters(), edge.speedKph(),
                    edge.speedSource(), edge.roadType(), edge.name(), edge.oneway(), edge.pairedEdgeId(),
                    edge.physicalRoadId(), edge.geometry(), edge.osmWayId());
        }).toList();

        GraphValidationException failure = assertThrows(GraphValidationException.class,
                () -> new GraphBuilder(new GraphValidator()).build(nodes, edges));
        assertTrue(failure.issues().stream().anyMatch(issue -> issue.contains("missing from node")));
    }

    @Test
    void flagsUnsafeHaversineBoundsWithoutInvalidatingOtherwiseUsableGraph() {
        Node a = new Node("a", 0, 0, null);
        Node b = new Node("b", 0, 0.001, null);
        Edge edge = new Edge("ab", "a", "b", 10, null, null, "residential", null, true,
                null, "road", List.of(new com.pathfinderx.model.Coordinate(0, 0),
                new com.pathfinderx.model.Coordinate(0.001, 0)), null);

        GraphValidationResult result = new GraphValidator().validate(List.of(a, b), List.of(edge));

        assertTrue(result.valid());
        assertFalse(result.haversineHeuristicSafe());
        assertTrue(result.warnings().get(0).contains("ZERO_FALLBACK"));
    }

    @Test
    void rejectsUnattributedSpeedSourcesInsteadOfTreatingThemAsObservedData() {
        Node a = new Node("a", 16.45, 80.5, null);
        Node b = new Node("b", 16.45, 80.501, null);
        Edge edge = new Edge("ab", "a", "b", 120, 30.0, "live", "residential", null, true,
                null, "road", List.of(new com.pathfinderx.model.Coordinate(80.5, 16.45),
                new com.pathfinderx.model.Coordinate(80.501, 16.45)), null);

        GraphValidationResult result = new GraphValidator().validate(List.of(a, b), List.of(edge));

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(issue -> issue.contains("speedSource must be tagged or assumed")));
    }
}
