package com.pathfinderx.dto;

public record AlgorithmComparison(RouteResponse route, long medianExecutionTimeNanos, int medianExploredNodeCount) {}
