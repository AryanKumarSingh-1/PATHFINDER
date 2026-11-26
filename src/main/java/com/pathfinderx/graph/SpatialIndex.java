package com.pathfinderx.graph;

import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.model.Node;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Uniform latitude/longitude grid used for bounded nearest-node searches. */
public final class SpatialIndex {
    private static final double CELL_DEGREES = 0.001;
    private static final double METERS_PER_LATITUDE_DEGREE = 111_195.08;
    private final Map<Cell, List<Node>> cells = new HashMap<>();

    public SpatialIndex(Graph graph) {
        for (Node node : graph.nodes().values()) {
            Cell cell = cell(node.lat(), node.lon());
            cells.computeIfAbsent(cell, ignored -> new ArrayList<>()).add(node);
        }
    }

    public Match nearest(double lat, double lon, double maximumDistanceMeters) {
        if (!Double.isFinite(lat) || lat < -90 || lat > 90 || !Double.isFinite(lon) || lon < -180 || lon > 180) {
            throw new RoutingException("INVALID_REQUEST", "lat and lon must be finite WGS84 coordinates.");
        }
        if (!Double.isFinite(maximumDistanceMeters) || maximumDistanceMeters <= 0) {
            throw new IllegalArgumentException("maximumDistanceMeters must be positive and finite");
        }

        double latitudeRadius = maximumDistanceMeters / METERS_PER_LATITUDE_DEGREE;
        double cosine = Math.abs(Math.cos(Math.toRadians(lat)));
        double longitudeRadius = cosine < 1e-8 ? 360 : Math.min(360, latitudeRadius / cosine);
        int minLatCell = floorCell(Math.max(-90, lat - latitudeRadius));
        int maxLatCell = floorCell(Math.min(90, lat + latitudeRadius));
        int minLonCell = floorCell(Math.max(-180, lon - longitudeRadius));
        int maxLonCell = floorCell(Math.min(180, lon + longitudeRadius));

        Node nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (int latCell = minLatCell; latCell <= maxLatCell; latCell++) {
            for (int lonCell = minLonCell; lonCell <= maxLonCell; lonCell++) {
                for (Node candidate : cells.getOrDefault(new Cell(latCell, lonCell), List.of())) {
                    double distance = GraphValidator.haversineMeters(lat, lon, candidate.lat(), candidate.lon());
                    if (distance < nearestDistance || (Double.compare(distance, nearestDistance) == 0
                            && (nearest == null || candidate.id().compareTo(nearest.id()) < 0))) {
                        nearest = candidate;
                        nearestDistance = distance;
                    }
                }
            }
        }
        if (nearest == null || nearestDistance > maximumDistanceMeters) {
            throw new RoutingException("NO_NEARBY_NODE", "No graph node is within " + maximumDistanceMeters + " metres.");
        }
        return new Match(nearest, nearestDistance);
    }

    private static Cell cell(double lat, double lon) {
        return new Cell(floorCell(lat), floorCell(lon));
    }

    private static int floorCell(double coordinate) {
        return (int) Math.floor(coordinate / CELL_DEGREES);
    }

    public record Match(Node node, double distanceMeters) {}
    private record Cell(int latitude, int longitude) {}
}
