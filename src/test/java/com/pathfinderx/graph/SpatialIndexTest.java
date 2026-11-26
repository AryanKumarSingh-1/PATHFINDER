package com.pathfinderx.graph;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pathfinderx.algorithm.RoutingException;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpatialIndexTest {
    private Graph graph() throws Exception {
        return new GraphLoader(new ObjectMapper(), new GraphBuilder(new GraphValidator()))
                .load(Path.of("data", "fixtures", "test-nodes.json"), Path.of("data", "fixtures", "test-edges.json"));
    }

    @Test
    void findsNearestNodeInsideTheSnapLimit() throws Exception {
        var match = new SpatialIndex(graph()).nearest(16.45001, 80.50001, 150);

        assertEquals("test-a", match.node().id());
        assertTrue(match.distanceMeters() < 2);
    }

    @Test
    void rejectsCoordinatesOutsideWgs84AndClicksBeyondMaximumRange() throws Exception {
        SpatialIndex index = new SpatialIndex(graph());

        RoutingException invalid = assertThrows(RoutingException.class, () -> index.nearest(91, 80.5, 150));
        assertEquals("INVALID_REQUEST", invalid.code());
        RoutingException distant = assertThrows(RoutingException.class, () -> index.nearest(16.6, 80.7, 150));
        assertEquals("NO_NEARBY_NODE", distant.code());
    }
}
