package com.pathfinderx.dto;

import com.pathfinderx.model.Coordinate;

import java.util.List;

public record RouteGeometry(String type, List<Coordinate> coordinates) {
    public RouteGeometry(List<Coordinate> coordinates) {
        this("LineString", List.copyOf(coordinates));
    }
}
