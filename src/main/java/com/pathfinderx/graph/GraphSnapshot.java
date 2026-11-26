package com.pathfinderx.graph;

import com.pathfinderx.model.Edge;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Immutable view of the base graph, runtime closures and the version used by a calculation. */
public record GraphSnapshot(Graph graph, long graphVersion, Set<String> closedEdgeIds) {
    public GraphSnapshot {
        if (graph == null) throw new IllegalArgumentException("graph is required");
        closedEdgeIds = Collections.unmodifiableSet(new LinkedHashSet<>(closedEdgeIds));
    }

    public boolean isClosed(String edgeId) {
        return closedEdgeIds.contains(edgeId);
    }

    public boolean isTraversable(Edge edge) {
        return !isClosed(edge.id());
    }
}
