package com.pathfinderx.model;

import java.util.List;

/** Immutable, directed road segment. Runtime closure state belongs only to GraphManager. */
public record Edge(
        String id,
        String from,
        String to,
        double distanceMeters,
        Double speedKph,
        String speedSource,
        String roadType,
        String name,
        boolean oneway,
        String pairedEdgeId,
        String physicalRoadId,
        List<Coordinate> geometry,
        String osmWayId) {

    public Edge {
        geometry = geometry == null ? null : List.copyOf(geometry);
    }
}
