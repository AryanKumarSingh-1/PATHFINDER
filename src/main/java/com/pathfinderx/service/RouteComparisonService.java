package com.pathfinderx.service;

import com.pathfinderx.algorithm.AStarAlgorithm;
import com.pathfinderx.algorithm.DijkstraAlgorithm;
import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.algorithm.RoutingAlgorithm;
import com.pathfinderx.algorithm.SearchResult;
import com.pathfinderx.dto.AlgorithmComparison;
import com.pathfinderx.dto.CompareRequest;
import com.pathfinderx.dto.CompareResponse;
import com.pathfinderx.dto.RouteResponse;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.model.CostMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Compares both algorithms on one immutable snapshot, with alternating measurements and medians. */
public final class RouteComparisonService {
    public static final int WARMUP_RUNS = 2;
    public static final int MEASURED_RUNS = 7;
    private static final double COST_ABSOLUTE_TOLERANCE = 1e-7;
    private final GraphManager graphManager;
    private final String datasetId;
    private final RoutingAlgorithm dijkstra = new DijkstraAlgorithm();
    private final RoutingAlgorithm astar = new AStarAlgorithm();

    public RouteComparisonService(GraphManager graphManager, String datasetId) {
        this.graphManager = graphManager;
        this.datasetId = datasetId;
    }

    public CompareResponse compare(CompareRequest request) {
        if (request == null || blank(request.sourceNodeId()) || blank(request.destinationNodeId())) {
            throw new RoutingException("INVALID_REQUEST", "sourceNodeId and destinationNodeId are required.");
        }
        if (graphManager == null || blank(datasetId)) throw new RoutingException("DATASET_UNAVAILABLE", "The routing dataset is not loaded.");
        CostMode mode;
        try { mode = CostMode.valueOf(request.costMode() == null ? "" : request.costMode()); }
        catch (IllegalArgumentException invalid) { throw new RoutingException("INVALID_REQUEST", "costMode must be SHORTEST_DISTANCE or ESTIMATED_FASTEST."); }

        GraphSnapshot snapshot = graphManager.snapshot();
        String source = request.sourceNodeId();
        String destination = request.destinationNodeId();
        // Each algorithm receives the same snapshot and request. Warm-ups are paired before measurement.
        for (int i = 0; i < WARMUP_RUNS; i++) runPair(i % 2 == 0, snapshot, source, destination, mode);

        List<Long> dijkstraTimes = new ArrayList<>();
        List<Integer> dijkstraExplored = new ArrayList<>();
        List<Long> astarTimes = new ArrayList<>();
        List<Integer> astarExplored = new ArrayList<>();
        SearchResult lastDijkstra = null;
        SearchResult lastAstar = null;
        for (int i = 0; i < MEASURED_RUNS; i++) {
            boolean dijkstraFirst = i % 2 == 0;
            SearchResult first = (dijkstraFirst ? dijkstra : astar).search(snapshot, source, destination, mode);
            SearchResult second = (dijkstraFirst ? astar : dijkstra).search(snapshot, source, destination, mode);
            if (dijkstraFirst) { lastDijkstra = first; lastAstar = second; }
            else { lastAstar = first; lastDijkstra = second; }
            dijkstraTimes.add(lastDijkstra.metrics().executionTimeNanos());
            dijkstraExplored.add(lastDijkstra.metrics().exploredNodeCount());
            astarTimes.add(lastAstar.metrics().executionTimeNanos());
            astarExplored.add(lastAstar.metrics().exploredNodeCount());
        }
        boolean agree = Math.abs(lastDijkstra.cost() - lastAstar.cost()) <= Math.max(COST_ABSOLUTE_TOLERANCE,
                Math.max(Math.abs(lastDijkstra.cost()), Math.abs(lastAstar.cost())) * 1e-9);
        AlgorithmComparison dijkstraResult = new AlgorithmComparison(
                RouteResponse.from(lastDijkstra, source, destination, datasetId, snapshot.graphVersion()), medianRouteMedian(dijkstraTimes), medianRouteMedianInt(dijkstraExplored));
        AlgorithmComparison astarResult = new AlgorithmComparison(
                RouteResponse.from(lastAstar, source, destination, datasetId, snapshot.graphVersion()), medianRouteMedian(astarTimes), medianRouteMedianInt(astarExplored));
        return new CompareResponse(datasetId, snapshot.graphVersion(), mode, WARMUP_RUNS, MEASURED_RUNS, agree, dijkstraResult, astarResult);
    }

    private void runPair(boolean dijkstraFirst, GraphSnapshot snapshot, String source, String destination, CostMode mode) {
        if (dijkstraFirst) { dijkstra.search(snapshot, source, destination, mode); astar.search(snapshot, source, destination, mode); }
        else { astar.search(snapshot, source, destination, mode); dijkstra.search(snapshot, source, destination, mode); }
    }

    private long medianRouteMedian(List<Long> values) {
        List<Long> sorted = new ArrayList<>(values); Collections.sort(sorted); return sorted.get(sorted.size() / 2);
    }
    private int medianRouteMedianInt(List<Integer> values) {
        List<Integer> sorted = new ArrayList<>(values); Collections.sort(sorted); return sorted.get(sorted.size() / 2);
    }
    private boolean blank(String value) { return value == null || value.isBlank(); }
}
