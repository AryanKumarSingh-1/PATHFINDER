package com.pathfinderx.dto;

import com.pathfinderx.model.CostMode;

public record CompareResponse(String datasetId, long graphVersion, CostMode costMode, int warmupRuns,
                              int measuredRuns, boolean sameOptimalCost, AlgorithmComparison dijkstra,
                              AlgorithmComparison astar) {}
