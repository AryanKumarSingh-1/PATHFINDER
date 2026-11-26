package com.pathfinderx.graph;

import java.util.List;

public record ClosureState(long graphVersion, List<String> closedEdgeIds) {
    public ClosureState {
        closedEdgeIds = List.copyOf(closedEdgeIds);
    }
}
