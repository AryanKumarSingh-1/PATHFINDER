package com.pathfinderx.algorithm;

import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.model.CostMode;

public interface RoutingAlgorithm {
    SearchResult search(GraphSnapshot snapshot, String sourceNodeId, String destinationNodeId, CostMode costMode);
}
