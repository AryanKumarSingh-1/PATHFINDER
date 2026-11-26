package com.pathfinderx.dto;

import com.pathfinderx.algorithm.AlgorithmMetrics;
import com.pathfinderx.algorithm.SearchResult;
import com.pathfinderx.model.CostMode;

import java.util.List;

public record RouteResponse(
        String algorithm,
        CostMode costMode,
        String sourceNodeId,
        String destinationNodeId,
        List<String> nodeIds,
        List<String> edgeIds,
        RouteGeometry geometry,
        double distanceMeters,
        Double estimatedSeconds,
        double cost,
        String costUnit,
        String timeSource,
        int exploredNodeCount,
        int settledNodeCount,
        long relaxationCount,
        long queuePushCount,
        long executionTimeNanos,
        String heuristicMode,
        String datasetId,
        long graphVersion) {

    public RouteResponse {
        nodeIds = List.copyOf(nodeIds);
        edgeIds = List.copyOf(edgeIds);
    }

    public static RouteResponse from(SearchResult result, String sourceNodeId, String destinationNodeId,
                                     String datasetId, long graphVersion) {
        AlgorithmMetrics metrics = result.metrics();
        return new RouteResponse(result.algorithm(), result.costMode(), sourceNodeId, destinationNodeId,
                result.path().nodeIds(), result.path().edgeIds(), new RouteGeometry(result.path().coordinates()),
                result.path().distanceMeters(), result.path().estimatedSeconds(), result.cost(), result.costUnit(),
                result.timeSource(), metrics.exploredNodeCount(), metrics.settledNodeCount(), metrics.relaxationCount(),
                metrics.queuePushCount(), metrics.executionTimeNanos(), result.heuristicMode(), datasetId, graphVersion);
    }
}
