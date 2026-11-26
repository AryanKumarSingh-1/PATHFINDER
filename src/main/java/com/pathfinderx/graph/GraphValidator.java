package com.pathfinderx.graph;

import com.pathfinderx.model.Coordinate;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Validates graph identity, references, WGS84 coordinates, edge costs and heuristic safety. */
public final class GraphValidator {
    private static final double HEURISTIC_TOLERANCE_METERS = 0.5;
    private static final double GEOMETRY_ENDPOINT_TOLERANCE_METERS = 1.0;

    public GraphValidationResult validate(List<Node> nodes, List<Edge> edges) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (nodes == null || edges == null) {
            errors.add("nodes and edges must be JSON arrays");
            return new GraphValidationResult(errors, warnings, false);
        }
        Map<String, Node> nodesById = new HashMap<>();
        Map<String, Edge> edgesById = new HashMap<>();

        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            String at = "node[" + i + "]";
            if (node == null) {
                errors.add(at + " is null");
                continue;
            }
            if (blank(node.id())) errors.add(at + " has an empty id");
            else if (nodesById.putIfAbsent(node.id(), node) != null) errors.add("duplicate node id: " + node.id());
            if (!Double.isFinite(node.lat()) || node.lat() < -90 || node.lat() > 90) {
                errors.add(at + " has an invalid latitude");
            }
            if (!Double.isFinite(node.lon()) || node.lon() < -180 || node.lon() > 180) {
                errors.add(at + " has an invalid longitude");
            }
        }

        boolean heuristicSafe = true;
        for (int i = 0; i < edges.size(); i++) {
            Edge edge = edges.get(i);
            String at = "edge[" + i + "]";
            if (edge == null) {
                errors.add(at + " is null");
                continue;
            }
            if (blank(edge.id())) errors.add(at + " has an empty id");
            else if (edgesById.putIfAbsent(edge.id(), edge) != null) errors.add("duplicate edge id: " + edge.id());
            if (blank(edge.from()) || !nodesById.containsKey(edge.from())) errors.add(at + " references missing from node: " + edge.from());
            if (blank(edge.to()) || !nodesById.containsKey(edge.to())) errors.add(at + " references missing to node: " + edge.to());
            if (!Double.isFinite(edge.distanceMeters()) || edge.distanceMeters() <= 0) errors.add(at + " must have a positive finite distanceMeters");
            if (edge.speedKph() != null && (!Double.isFinite(edge.speedKph()) || edge.speedKph() <= 0)) {
                errors.add(at + " has an invalid speedKph");
            }
            if (edge.speedKph() != null && blank(edge.speedSource())) errors.add(at + " speedKph requires speedSource");
            if (edge.speedKph() != null && !"tagged".equals(edge.speedSource()) && !"assumed".equals(edge.speedSource())) {
                errors.add(at + " speedSource must be tagged or assumed when speedKph is present");
            }
            if (edge.speedKph() == null && !blank(edge.speedSource())) errors.add(at + " speedSource must be null when speedKph is absent");
            if (edge.geometry() == null || edge.geometry().size() < 2) {
                errors.add(at + " must have at least two geometry coordinates");
            } else {
                for (Coordinate coordinate : edge.geometry()) {
                    if (coordinate == null || !validCoordinate(coordinate)) {
                        errors.add(at + " has an invalid geometry coordinate");
                        break;
                    }
                }
                Node from = nodesById.get(edge.from());
                Node to = nodesById.get(edge.to());
                if (from != null && to != null && validCoordinate(edge.geometry().get(0))
                        && validCoordinate(edge.geometry().get(edge.geometry().size() - 1))) {
                    Coordinate first = edge.geometry().get(0);
                    Coordinate last = edge.geometry().get(edge.geometry().size() - 1);
                    if (haversineMeters(from.lat(), from.lon(), first.latitude(), first.longitude()) > GEOMETRY_ENDPOINT_TOLERANCE_METERS
                            || haversineMeters(to.lat(), to.lon(), last.latitude(), last.longitude()) > GEOMETRY_ENDPOINT_TOLERANCE_METERS) {
                        errors.add(at + " geometry endpoints do not match its directed from/to nodes");
                    }
                }
            }

            Node from = nodesById.get(edge.from());
            Node to = nodesById.get(edge.to());
            if (from != null && to != null && Double.isFinite(edge.distanceMeters()) && edge.distanceMeters() > 0) {
                double straightLineMeters = haversineMeters(from.lat(), from.lon(), to.lat(), to.lon());
                if (edge.distanceMeters() + HEURISTIC_TOLERANCE_METERS < straightLineMeters) heuristicSafe = false;
            }
        }

        for (Edge edge : edges) {
            if (edge == null || blank(edge.pairedEdgeId())) continue;
            Edge paired = edgesById.get(edge.pairedEdgeId());
            if (paired == null) {
                errors.add("edge " + edge.id() + " references missing paired edge: " + edge.pairedEdgeId());
            } else if (!edge.id().equals(paired.pairedEdgeId()) || !safeEquals(edge.from(), paired.to()) || !safeEquals(edge.to(), paired.from())) {
                errors.add("edge " + edge.id() + " has an inconsistent paired edge " + paired.id());
            } else if (!blank(edge.physicalRoadId()) && !edge.physicalRoadId().equals(paired.physicalRoadId())) {
                errors.add("paired edges " + edge.id() + " and " + paired.id() + " have different physicalRoadId values");
            }
        }

        if (!heuristicSafe) warnings.add("At least one edge is shorter than the endpoint Haversine distance; A* must use ZERO_FALLBACK.");
        return new GraphValidationResult(errors, warnings, heuristicSafe);
    }

    public static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double earthRadiusMeters = 6_371_008.8;
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double deltaPhi = Math.toRadians(lat2 - lat1);
        double deltaLambda = Math.toRadians(lon2 - lon1);
        double a = Math.sin(deltaPhi / 2) * Math.sin(deltaPhi / 2)
                + Math.cos(phi1) * Math.cos(phi2) * Math.sin(deltaLambda / 2) * Math.sin(deltaLambda / 2);
        double boundedA = Math.max(0, Math.min(1, a));
        return 2 * earthRadiusMeters * Math.atan2(Math.sqrt(boundedA), Math.sqrt(1 - boundedA));
    }

    private static boolean validCoordinate(Coordinate coordinate) {
        return Double.isFinite(coordinate.latitude()) && coordinate.latitude() >= -90 && coordinate.latitude() <= 90
                && Double.isFinite(coordinate.longitude()) && coordinate.longitude() >= -180 && coordinate.longitude() <= 180;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean safeEquals(String first, String second) {
        return first == null ? second == null : first.equals(second);
    }
}
