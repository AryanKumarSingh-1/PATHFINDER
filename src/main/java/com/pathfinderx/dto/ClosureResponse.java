package com.pathfinderx.dto;

import java.util.List;

public record ClosureResponse(long graphVersion, List<String> closedEdgeIds, List<String> closedNow) {
    public ClosureResponse {
        closedEdgeIds = List.copyOf(closedEdgeIds);
        closedNow = List.copyOf(closedNow);
    }
}
