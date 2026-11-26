package com.pathfinderx.dto;

import java.util.List;

public record ResetClosuresResponse(long graphVersion, List<String> closedEdgeIds, boolean reset) {
    public ResetClosuresResponse {
        closedEdgeIds = List.copyOf(closedEdgeIds);
    }
}
