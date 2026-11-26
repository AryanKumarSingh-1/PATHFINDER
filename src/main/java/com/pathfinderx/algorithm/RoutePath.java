package com.pathfinderx.algorithm;

import com.pathfinderx.model.Coordinate;

import java.util.List;

public record RoutePath(
        List<String> nodeIds,
        List<String> edgeIds,
        List<Coordinate> coordinates,
        double distanceMeters,
        Double estimatedSeconds,
        String timeSource) {
    public RoutePath {
        nodeIds = List.copyOf(nodeIds);
        edgeIds = List.copyOf(edgeIds);
        coordinates = List.copyOf(coordinates);
    }
}
