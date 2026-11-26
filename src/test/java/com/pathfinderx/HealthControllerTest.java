package com.pathfinderx;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class HealthControllerTest {
    @Test
    void scaffoldHealthDoesNotClaimThatARoutingDatasetIsLoaded() {
        Map<String, Object> payload = new HealthController().initialPayload();

        assertEquals("unavailable", payload.get("status"));
        assertEquals("PATHFINDER X", payload.get("application"));
        assertFalse((Boolean) payload.get("datasetLoaded"));
        assertEquals(List.of("Routing dataset is unavailable; import and validate the OSM graph before routing."), payload.get("warnings"));
    }
}
