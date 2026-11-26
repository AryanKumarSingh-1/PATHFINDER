package com.pathfinderx.algorithm;

public record AlgorithmMetrics(
        int exploredNodeCount,
        int settledNodeCount,
        long relaxationCount,
        long queuePushCount,
        long executionTimeNanos) {}
