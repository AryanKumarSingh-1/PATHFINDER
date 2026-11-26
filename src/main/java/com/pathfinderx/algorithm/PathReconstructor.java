package com.pathfinderx.algorithm;

import com.pathfinderx.graph.Graph;
import com.pathfinderx.model.Coordinate;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Rebuilds the ordered directed path and concatenates its stored road geometry. */
public final class PathReconstructor {
    public RoutePath reconstruct(Graph graph, String sourceNodeId, String destinationNodeId,
                                 Map<String, Edge> predecessorEdges) {
        Node source = graph.nodes().get(sourceNodeId);
        if (source == null) throw new RoutingException("NODE_NOT_FOUND", "Source node was not found: " + sourceNodeId);
        if (!graph.nodes().containsKey(destinationNodeId)) {
            throw new RoutingException("NODE_NOT_FOUND", "Destination node was not found: " + destinationNodeId);
        }

        if (sourceNodeId.equals(destinationNodeId)) {
            Coordinate location = new Coordinate(source.lon(), source.lat());
            return new RoutePath(List.of(sourceNodeId), List.of(), List.of(location, location), 0, 0.0, null);
        }

        List<Edge> reversedEdges = new ArrayList<>();
        String cursor = destinationNodeId;
        while (!cursor.equals(sourceNodeId)) {
            Edge edge = predecessorEdges.get(cursor);
            if (edge == null || !cursor.equals(edge.to())) {
                throw new RoutingException("NO_ROUTE", "No route exists between the selected nodes.");
            }
            reversedEdges.add(edge);
            cursor = edge.from();
            if (reversedEdges.size() > graph.nodes().size()) {
                throw new IllegalStateException("Predecessor chain contains a cycle.");
            }
        }
        Collections.reverse(reversedEdges);

        List<String> nodeIds = new ArrayList<>();
        List<String> edgeIds = new ArrayList<>();
        List<Coordinate> coordinates = new ArrayList<>();
        nodeIds.add(sourceNodeId);
        double distanceMeters = 0;
        double estimatedSeconds = 0;
        boolean completeSpeedData = true;
        boolean taggedSpeed = false;
        boolean assumedSpeed = false;

        for (Edge edge : reversedEdges) {
            edgeIds.add(edge.id());
            nodeIds.add(edge.to());
            distanceMeters += edge.distanceMeters();
            if (edge.speedKph() == null || edge.speedKph() <= 0 || !Double.isFinite(edge.speedKph())) {
                completeSpeedData = false;
            } else {
                estimatedSeconds += edge.distanceMeters() / (edge.speedKph() * 1000.0 / 3600.0);
                taggedSpeed |= "tagged".equalsIgnoreCase(edge.speedSource());
                assumedSpeed |= "assumed".equalsIgnoreCase(edge.speedSource());
            }
            for (Coordinate coordinate : edge.geometry()) {
                if (coordinates.isEmpty() || !samePosition(coordinates.get(coordinates.size() - 1), coordinate)) coordinates.add(coordinate);
            }
        }

        Double seconds = completeSpeedData ? estimatedSeconds : null;
        String timeSource = seconds == null ? null : taggedSpeed && assumedSpeed ? "MIXED" : taggedSpeed ? "TAGGED" : "ASSUMED";
        return new RoutePath(nodeIds, edgeIds, coordinates, distanceMeters, seconds, timeSource);
    }

    private boolean samePosition(Coordinate first, Coordinate second) {
        return Double.compare(first.longitude(), second.longitude()) == 0
                && Double.compare(first.latitude(), second.latitude()) == 0;
    }
}
