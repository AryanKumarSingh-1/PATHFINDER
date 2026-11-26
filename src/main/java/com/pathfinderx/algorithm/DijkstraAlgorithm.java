package com.pathfinderx.algorithm;

import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.model.CostMode;
import com.pathfinderx.model.Edge;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Dijkstra shortest-path search using a binary heap and directed adjacency lists. */
public final class DijkstraAlgorithm implements RoutingAlgorithm {
    private final PathReconstructor pathReconstructor;

    public DijkstraAlgorithm() {
        this(new PathReconstructor());
    }

    public DijkstraAlgorithm(PathReconstructor pathReconstructor) {
        this.pathReconstructor = pathReconstructor;
    }

    @Override
    public SearchResult search(GraphSnapshot snapshot, String sourceNodeId, String destinationNodeId, CostMode costMode) {
        long startedAt = System.nanoTime();
        if (snapshot == null || costMode == null || sourceNodeId == null || destinationNodeId == null) {
            throw new RoutingException("INVALID_REQUEST", "Graph snapshot, source, destination and costMode are required.");
        }
        var graph = snapshot.graph();
        if (!graph.nodes().containsKey(sourceNodeId)) throw new RoutingException("NODE_NOT_FOUND", "Source node was not found: " + sourceNodeId);
        if (!graph.nodes().containsKey(destinationNodeId)) throw new RoutingException("NODE_NOT_FOUND", "Destination node was not found: " + destinationNodeId);
        if (costMode == CostMode.ESTIMATED_FASTEST) {
            boolean missingSpeed = graph.edgesById().values().stream()
                    .filter(snapshot::isTraversable)
                    .anyMatch(edge -> edge.speedKph() == null || !Double.isFinite(edge.speedKph()) || edge.speedKph() <= 0);
            if (missingSpeed) throw new RoutingException("FASTEST_MODE_UNAVAILABLE", "Estimated fastest routing requires valid speed data on every traversable edge.");
        }

        Comparator<QueueEntry> ordering = Comparator.comparingDouble(QueueEntry::cost)
                .thenComparing(QueueEntry::nodeId)
                .thenComparingLong(QueueEntry::sequence);
        PriorityQueue<QueueEntry> frontier = new PriorityQueue<>(ordering);
        Map<String, Double> costs = new HashMap<>();
        Map<String, Edge> predecessorEdges = new HashMap<>();
        Set<String> settled = new HashSet<>();
        long sequence = 0;
        long queuePushes = 0;
        long relaxations = 0;
        int explored = 0;

        costs.put(sourceNodeId, 0.0);
        frontier.add(new QueueEntry(sourceNodeId, 0, sequence++));
        queuePushes++;

        while (!frontier.isEmpty()) {
            QueueEntry current = frontier.poll();
            double bestKnown = costs.getOrDefault(current.nodeId(), Double.POSITIVE_INFINITY);
            if (Double.compare(current.cost(), bestKnown) != 0 || !settled.add(current.nodeId())) continue;
            explored++;
            if (current.nodeId().equals(destinationNodeId)) break;

            for (Edge edge : graph.outgoingEdges(current.nodeId())) {
                if (!snapshot.isTraversable(edge)) continue;
                relaxations++;
                double candidate = current.cost() + costMode.edgeCost(edge);
                double previous = costs.getOrDefault(edge.to(), Double.POSITIVE_INFINITY);
                if (candidate < previous) {
                    costs.put(edge.to(), candidate);
                    predecessorEdges.put(edge.to(), edge);
                    frontier.add(new QueueEntry(edge.to(), candidate, sequence++));
                    queuePushes++;
                }
            }
        }

        if (!settled.contains(destinationNodeId)) {
            throw new RoutingException("NO_ROUTE", "No route exists between the selected nodes with the current closures.");
        }

        RoutePath path = pathReconstructor.reconstruct(graph, sourceNodeId, destinationNodeId, predecessorEdges);
        double cost = costs.get(destinationNodeId);
        AlgorithmMetrics metrics = new AlgorithmMetrics(explored, settled.size(), relaxations, queuePushes,
                Math.max(0, System.nanoTime() - startedAt));
        return new SearchResult("DIJKSTRA", costMode, path, cost, costMode.costUnit(), path.timeSource(), metrics, null);
    }

    private record QueueEntry(String nodeId, double cost, long sequence) {}
}
