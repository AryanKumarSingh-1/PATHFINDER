package com.pathfinderx.graph;

import java.util.List;

public record ClosureUpdate(long graphVersion, List<String> closedEdgeIds, List<String> closedNow) {
    public ClosureUpdate {
        closedEdgeIds = List.copyOf(closedEdgeIds);
        closedNow = List.copyOf(closedNow);
    }
}
