package com.pathfinderx.graph;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pathfinderx.model.Edge;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphManagerTest {
    private Graph graph() throws Exception {
        return new GraphLoader(new ObjectMapper(), new GraphBuilder(new GraphValidator()))
                .load(Path.of("data", "fixtures", "test-nodes.json"), Path.of("data", "fixtures", "test-edges.json"));
    }

    @Test
    void closesPairedDirectionsAsOneVersionedMutationAndKeepsOlderSnapshotsStable() throws Exception {
        GraphManager manager = new GraphManager(graph());
        GraphSnapshot before = manager.snapshot();

        ClosureUpdate result = manager.closeEdge("test-ab", true, 1L);
        GraphSnapshot after = manager.snapshot();

        assertEquals(2, result.graphVersion());
        assertEquals(List.of("test-ab", "test-ba"), result.closedNow());
        assertEquals(List.of("test-ab", "test-ba"), result.closedEdgeIds());
        assertTrue(before.closedEdgeIds().isEmpty());
        assertEquals(1, before.graphVersion());
        assertTrue(after.isClosed("test-ab"));
        assertTrue(after.isClosed("test-ba"));
        assertTrue(after.graph().edgesById().get("test-ab") instanceof Edge);
        assertThrows(UnsupportedOperationException.class, () -> after.closedEdgeIds().clear());
    }

    @Test
    void repeatedCloseAndResetAreIdempotent() throws Exception {
        GraphManager manager = new GraphManager(graph());
        manager.closeEdge("test-ab", true, null);

        ClosureUpdate repeated = manager.closeEdge("test-ab", true, null);
        assertEquals(2, repeated.graphVersion());
        assertTrue(repeated.closedNow().isEmpty());

        ClosureState reset = manager.reset(2L);
        assertEquals(3, reset.graphVersion());
        assertTrue(reset.closedEdgeIds().isEmpty());
        ClosureState repeatedReset = manager.reset(null);
        assertEquals(3, repeatedReset.graphVersion());
    }

    @Test
    void closingOnlyRequestedDirectionDoesNotClosePairedDirection() throws Exception {
        GraphManager manager = new GraphManager(graph());
        ClosureUpdate result = manager.closeEdge("test-ab", false, null);

        assertEquals(List.of("test-ab"), result.closedEdgeIds());
        assertFalse(manager.snapshot().isClosed("test-ba"));
    }

    @Test
    void rejectsStaleVersionAndUnknownEdgeWithContractCodes() throws Exception {
        GraphManager manager = new GraphManager(graph());
        manager.closeEdge("test-ab", false, null);

        GraphManagerException stale = assertThrows(GraphManagerException.class,
                () -> manager.closeEdge("test-ac", false, 1L));
        assertEquals("GRAPH_VERSION_CONFLICT", stale.code());
        assertEquals(2, stale.currentGraphVersion());

        GraphManagerException missing = assertThrows(GraphManagerException.class,
                () -> manager.closeEdge("does-not-exist", true, null));
        assertEquals("EDGE_NOT_FOUND", missing.code());
    }
}
