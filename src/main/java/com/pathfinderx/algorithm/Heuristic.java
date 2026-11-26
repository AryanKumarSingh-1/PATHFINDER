package com.pathfinderx.algorithm;

import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.graph.GraphValidator;
import com.pathfinderx.model.CostMode;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;

/** Chooses a graph-validated lower bound or the correctness-preserving zero fallback. */
public final class Heuristic {
    public Profile assess(GraphSnapshot snapshot, CostMode costMode) {
        double maximumSpeedMps = 0;
        if (costMode == CostMode.ESTIMATED_FASTEST) {
            for (Edge edge : snapshot.graph().edgesById().values()) {
                if (!snapshot.isTraversable(edge)) continue;
                if (edge.speedKph() == null || !Double.isFinite(edge.speedKph()) || edge.speedKph() <= 0) {
                    throw new RoutingException("FASTEST_MODE_UNAVAILABLE",
                            "Estimated fastest routing requires valid speed data on every traversable edge.");
                }
                maximumSpeedMps = Math.max(maximumSpeedMps, edge.speedKph() / 3.6);
            }
        }
        String mode = snapshot.graph().validation().haversineHeuristicSafe() ? "HAVERSINE" : "ZERO_FALLBACK";
        return new Profile(mode, maximumSpeedMps);
    }

    public double estimate(Node node, Node goal, CostMode costMode, Profile profile) {
        if ("ZERO_FALLBACK".equals(profile.mode())) return 0;
        double distanceMeters = GraphValidator.haversineMeters(node.lat(), node.lon(), goal.lat(), goal.lon());
        if (costMode == CostMode.SHORTEST_DISTANCE) return distanceMeters;
        if (profile.maximumSpeedMps() <= 0) return 0;
        return distanceMeters / profile.maximumSpeedMps();
    }

    public record Profile(String mode, double maximumSpeedMps) {}
}
