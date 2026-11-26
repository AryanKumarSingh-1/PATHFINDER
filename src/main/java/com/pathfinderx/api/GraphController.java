package com.pathfinderx.api;

import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.config.DatasetContext;
import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.model.Edge;
import io.javalin.http.Context;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class GraphController {
    private final DatasetContext dataset;

    public GraphController(DatasetContext dataset) {
        this.dataset = dataset;
    }

    public void handleGraph(Context context) {
        if (dataset == null) {
            ApiExceptionHandler.handle(context, new RoutingException("DATASET_UNAVAILABLE", "The routing dataset is not loaded."));
            return;
        }
        GraphSnapshot snapshot = dataset.graphManager().snapshot();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("datasetId", dataset.datasetId());
        response.put("datasetName", value("datasetName", "PATHFINDER X OSM road graph"));
        response.put("source", "OpenStreetMap");
        response.put("retrievedAt", value("retrievedAt", null));
        response.put("attribution", value("attribution", "© OpenStreetMap contributors"));
        response.put("graphVersion", snapshot.graphVersion());
        response.put("nodeCount", snapshot.graph().nodes().size());
        response.put("directedEdgeCount", snapshot.graph().edgesById().size());
        response.put("physicalRoadCount", value("physicalRoadCount", 0));
        response.put("bounds", value("bounds", Map.of()));
        response.put("supportedCostModes", value("supportedCostModes", List.of("SHORTEST_DISTANCE")));
        response.put("warnings", dataset.healthWarnings());
        context.status(200).json(response);
    }

    public void handleEdge(Context context) {
        if (dataset == null) {
            ApiExceptionHandler.handle(context, new RoutingException("DATASET_UNAVAILABLE", "The routing dataset is not loaded."));
            return;
        }
        GraphSnapshot snapshot = dataset.graphManager().snapshot();
        String edgeId = context.pathParam("edgeId");
        Edge edge = snapshot.graph().edgesById().get(edgeId);
        if (edge == null) {
            ApiExceptionHandler.handle(context, new RoutingException("EDGE_NOT_FOUND", "Edge was not found: " + edgeId));
            return;
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", edge.id());
        response.put("from", edge.from());
        response.put("to", edge.to());
        response.put("distanceMeters", edge.distanceMeters());
        response.put("speedKph", edge.speedKph());
        response.put("speedSource", edge.speedSource());
        response.put("roadType", edge.roadType());
        response.put("name", edge.name());
        response.put("pairedEdgeId", edge.pairedEdgeId());
        response.put("physicalRoadId", edge.physicalRoadId());
        response.put("closed", snapshot.isClosed(edge.id()));
        response.put("graphVersion", snapshot.graphVersion());
        context.status(200).json(response);
    }

    private Object value(String name, Object fallback) {
        return dataset.metadata().getOrDefault(name, fallback);
    }
}
