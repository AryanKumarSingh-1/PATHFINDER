package com.pathfinderx.service;

import com.pathfinderx.algorithm.AStarAlgorithm;
import com.pathfinderx.algorithm.DijkstraAlgorithm;
import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.algorithm.RoutingAlgorithm;
import com.pathfinderx.algorithm.SearchResult;
import com.pathfinderx.dto.RouteRequest;
import com.pathfinderx.dto.RouteResponse;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.model.CostMode;

public final class RouteService {
    private final GraphManager graphManager;
    private final String datasetId;
    private final RoutingAlgorithm dijkstra;
    private final RoutingAlgorithm aStar;

    public RouteService(GraphManager graphManager, String datasetId) {
        this(graphManager, datasetId, new DijkstraAlgorithm(), new AStarAlgorithm());
    }

    public RouteService(GraphManager graphManager, String datasetId, RoutingAlgorithm dijkstra, RoutingAlgorithm aStar) {
        this.graphManager = graphManager;
        this.datasetId = datasetId;
        this.dijkstra = dijkstra;
        this.aStar = aStar;
    }

    public RouteResponse route(RouteRequest request) {
        if (request == null || blank(request.sourceNodeId()) || blank(request.destinationNodeId())) {
            throw new RoutingException("INVALID_REQUEST", "sourceNodeId and destinationNodeId are required.");
        }
        RoutingAlgorithm algorithm = switch (request.algorithm() == null ? "" : request.algorithm()) {
            case "DIJKSTRA" -> dijkstra;
            case "ASTAR" -> aStar;
            default -> throw new RoutingException("INVALID_REQUEST", "algorithm must be DIJKSTRA or ASTAR.");
        };
        CostMode costMode;
        try {
            costMode = CostMode.valueOf(request.costMode() == null ? "" : request.costMode());
        } catch (IllegalArgumentException invalidMode) {
            throw new RoutingException("INVALID_REQUEST", "costMode must be SHORTEST_DISTANCE or ESTIMATED_FASTEST.");
        }
        if (graphManager == null || blank(datasetId)) {
            throw new RoutingException("DATASET_UNAVAILABLE", "The routing dataset is not loaded.");
        }

        GraphSnapshot snapshot = graphManager.snapshot();
        SearchResult result = algorithm.search(snapshot, request.sourceNodeId(), request.destinationNodeId(), costMode);
        return RouteResponse.from(result, request.sourceNodeId(), request.destinationNodeId(), datasetId, snapshot.graphVersion());
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
