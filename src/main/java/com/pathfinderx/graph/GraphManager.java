package com.pathfinderx.graph;

import com.pathfinderx.model.Edge;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Owns all mutable runtime closure state for the immutable base graph. */
public final class GraphManager {
    private final Graph baseGraph;
    private final Set<String> closedEdgeIds = new LinkedHashSet<>();
    private long graphVersion = 1;

    public GraphManager(Graph baseGraph) {
        if (baseGraph == null) throw new IllegalArgumentException("baseGraph is required");
        this.baseGraph = baseGraph;
    }

    public synchronized GraphSnapshot snapshot() {
        return new GraphSnapshot(baseGraph, graphVersion, closedEdgeIds);
    }

    public synchronized ClosureState closureState() {
        return new ClosureState(graphVersion, List.copyOf(closedEdgeIds));
    }

    public synchronized ClosureUpdate closeEdge(String edgeId, boolean closePairedDirection, Long expectedGraphVersion) {
        validateExpectedVersion(expectedGraphVersion);
        Edge edge = baseGraph.edgesById().get(edgeId);
        if (edge == null) throw new GraphManagerException("EDGE_NOT_FOUND", "Edge was not found: " + edgeId, graphVersion);

        List<String> closedNow = new ArrayList<>();
        addIfNew(edge.id(), closedNow);
        if (closePairedDirection && edge.pairedEdgeId() != null) addIfNew(edge.pairedEdgeId(), closedNow);
        if (!closedNow.isEmpty()) graphVersion++;
        return new ClosureUpdate(graphVersion, List.copyOf(closedEdgeIds), closedNow);
    }

    public synchronized ClosureState reset(Long expectedGraphVersion) {
        validateExpectedVersion(expectedGraphVersion);
        if (!closedEdgeIds.isEmpty()) {
            closedEdgeIds.clear();
            graphVersion++;
        }
        return new ClosureState(graphVersion, List.of());
    }

    private void addIfNew(String edgeId, List<String> closedNow) {
        if (closedEdgeIds.add(edgeId)) closedNow.add(edgeId);
    }

    private void validateExpectedVersion(Long expectedGraphVersion) {
        if (expectedGraphVersion != null && expectedGraphVersion != graphVersion) {
            throw new GraphManagerException("GRAPH_VERSION_CONFLICT",
                    "Expected graph version " + expectedGraphVersion + " but current version is " + graphVersion + ".",
                    graphVersion);
        }
    }
}
