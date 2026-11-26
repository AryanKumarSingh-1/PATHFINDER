package com.pathfinderx.dto;

import java.util.List;

public record ClosureStateResponse(long graphVersion, List<String> closedEdgeIds) {
    public ClosureStateResponse {
        closedEdgeIds = List.copyOf(closedEdgeIds);
    }
}
