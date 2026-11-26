package com.pathfinderx.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.List;

/** A WGS84 coordinate, serialized in GeoJSON order: [longitude, latitude]. */
public record Coordinate(double longitude, double latitude) {
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static Coordinate fromGeoJsonPair(List<Double> pair) {
        if (pair == null || pair.size() != 2 || pair.get(0) == null || pair.get(1) == null) {
            throw new IllegalArgumentException("A coordinate must contain [longitude, latitude].");
        }
        return new Coordinate(pair.get(0), pair.get(1));
    }

    @JsonValue
    public List<Double> toGeoJsonPair() {
        return List.of(longitude, latitude);
    }
}
