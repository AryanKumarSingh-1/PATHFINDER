package com.pathfinderx.model;

import com.pathfinderx.algorithm.RoutingException;

public enum CostMode {
    SHORTEST_DISTANCE("METRES"),
    ESTIMATED_FASTEST("SECONDS");

    private final String costUnit;

    CostMode(String costUnit) {
        this.costUnit = costUnit;
    }

    public String costUnit() {
        return costUnit;
    }

    public double edgeCost(Edge edge) {
        if (this == SHORTEST_DISTANCE) return edge.distanceMeters();
        if (edge.speedKph() == null || !Double.isFinite(edge.speedKph()) || edge.speedKph() <= 0) {
            throw new RoutingException("FASTEST_MODE_UNAVAILABLE", "A traversable edge has no valid speed estimate.");
        }
        return edge.distanceMeters() / (edge.speedKph() * 1000.0 / 3600.0);
    }
}
