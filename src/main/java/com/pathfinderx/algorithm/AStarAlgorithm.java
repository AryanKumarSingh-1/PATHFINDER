package com.pathfinderx.algorithm;

import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.model.CostMode;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** A* with a validated Haversine lower bound or an explicit zero-heuristic fallback. */
public final class AStarAlgorithm implements RoutingAlgorithm {
    private final Heuristic heuristic;
    private final PathReconstructor pathReconstructor;

    public AStarAlgorithm() {
        this(new Heuristic(), new PathReconstructor());
    }

    public AStarAlgorithm(Heuristic heuristic, PathReconstructor pathReconstructor) {
        this.heuristic = heuristic;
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

        Heuristic.Profile profile = heuristic.assess(snapshot, costMode);
        Node goal = graph.nodes().get(destinationNodeId);
        Comparator<QueueEntry> ordering = Comparator.comparingDouble(QueueEntry::estimatedTotalCost)
                .thenComparingDouble(QueueEntry::costSoFar)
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
        double initialHeuristic = heuristic.estimate(graph.nodes().get(sourceNodeId), goal, costMode, profile);
        frontier.add(new QueueEntry(sourceNodeId, 0, initialHeuristic, sequence++));
        queuePushes++;

        while (!frontier.isEmpty()) {
            QueueEntry current = frontier.poll();
            double bestKnown = costs.getOrDefault(current.nodeId(), Double.POSITIVE_INFINITY);
            if (Double.compare(current.costSoFar(), bestKnown) != 0 || !settled.add(current.nodeId())) continue;
            explored++;
            if (current.nodeId().equals(destinationNodeId)) break;

            for (Edge edge : snapshot.graph().outgoingEdges(current.nodeId())) {
                if (!snapshot.isTraversable(edge)) continue;
                relaxations++;
                double candidate = current.costSoFar() + costMode.edgeCost(edge);
                double previous = costs.getOrDefault(edge.to(), Double.POSITIVE_INFINITY);
                if (candidate < previous) {
                    costs.put(edge.to(), candidate);
                    predecessorEdges.put(edge.to(), edge);
                    double estimate = heuristic.estimate(graph.nodes().get(edge.to()), goal, costMode, profile);
                    frontier.add(new QueueEntry(edge.to(), candidate, candidate + estimate, sequence++));
                    queuePushes++;
                }
            }
        }

        if (!settled.contains(destinationNodeId)) {
            throw new RoutingException("NO_ROUTE", "No route exists between the selected nodes with the current closures.");
        }
        RoutePath path = pathReconstructor.reconstruct(graph, sourceNodeId, destinationNodeId, predecessorEdges);
        AlgorithmMetrics metrics = new AlgorithmMetrics(explored, settled.size(), relaxations, queuePushes,
                Math.max(0, System.nanoTime() - startedAt));
        return new SearchResult("ASTAR", costMode, path, costs.get(destinationNodeId), costMode.costUnit(),
                path.timeSource(), metrics, profile.mode());
    }

    private record QueueEntry(String nodeId, double costSoFar, double estimatedTotalCost, long sequence) {}
}
