package com.pathfinderx.algorithm;

import com.pathfinderx.model.CostMode;

public record SearchResult(
        String algorithm,
        CostMode costMode,
        RoutePath path,
        double cost,
        String costUnit,
        String timeSource,
        AlgorithmMetrics metrics,
        String heuristicMode) {}
