package com.pathfinderx.service;

import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.dto.ClosureRequest;
import com.pathfinderx.dto.ClosureResponse;
import com.pathfinderx.dto.ClosureStateResponse;
import com.pathfinderx.dto.ResetClosuresRequest;
import com.pathfinderx.dto.ResetClosuresResponse;
import com.pathfinderx.graph.ClosureState;
import com.pathfinderx.graph.ClosureUpdate;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.model.Edge;

public final class SimulationService {
    private final GraphManager graphManager;

    public SimulationService(GraphManager graphManager) { this.graphManager = graphManager; }

    public ClosureStateResponse current() {
        ensureAvailable();
        ClosureState state = graphManager.closureState();
        return new ClosureStateResponse(state.graphVersion(), state.closedEdgeIds());
    }

    public ClosureResponse close(ClosureRequest request) {
        ensureAvailable();
        if (request == null || request.edgeId() == null || request.edgeId().isBlank()) {
            throw new RoutingException("INVALID_REQUEST", "edgeId is required.");
        }
        GraphSnapshot snapshot = graphManager.snapshot();
        Edge edge = snapshot.graph().edgesById().get(request.edgeId());
        if (edge == null) throw new RoutingException("EDGE_NOT_FOUND", "Edge was not found: " + request.edgeId());
        ClosureUpdate result = graphManager.closeEdge(edge.id(), Boolean.TRUE.equals(request.closePairedDirection()), request.expectedGraphVersion());
        return new ClosureResponse(result.graphVersion(), result.closedEdgeIds(), result.closedNow());
    }

    public ResetClosuresResponse reset(ResetClosuresRequest request) {
        ensureAvailable();
        ClosureState state = graphManager.reset(request == null ? null : request.expectedGraphVersion());
        return new ResetClosuresResponse(state.graphVersion(), state.closedEdgeIds(), true);
    }

    private void ensureAvailable() {
        if (graphManager == null) throw new RoutingException("DATASET_UNAVAILABLE", "The routing dataset is not loaded.");
    }
}
