package com.pathfinderx;

import io.javalin.http.Context;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphSnapshot;
import java.util.ArrayList;

final class HealthController {
    private final GraphManager graphManager;
    private final String datasetId;
    private final List<String> warnings;

    HealthController() {
        this(null, null, List.of());
    }

    HealthController(GraphManager graphManager, String datasetId) {
        this(graphManager, datasetId, List.of());
    }

    HealthController(GraphManager graphManager, String datasetId, List<String> warnings) {
        this.graphManager = graphManager;
        this.datasetId = datasetId;
        this.warnings = List.copyOf(warnings);
    }

    Map<String, Object> initialPayload() {
        Map<String, Object> body = new LinkedHashMap<>();
        boolean loaded = graphManager != null && datasetId != null && !datasetId.isBlank();
        GraphSnapshot snapshot = loaded ? graphManager.snapshot() : null;
        body.put("status", loaded ? "ok" : "unavailable");
        body.put("application", "PATHFINDER X");
        body.put("datasetLoaded", loaded);
        body.put("datasetId", loaded ? datasetId : null);
        body.put("graphVersion", loaded ? snapshot.graphVersion() : 0);
        body.put("nodeCount", loaded ? snapshot.graph().nodes().size() : 0);
        body.put("directedEdgeCount", loaded ? snapshot.graph().edgesById().size() : 0);
        List<String> currentWarnings = new ArrayList<>(warnings);
        if (loaded) currentWarnings.addAll(snapshot.graph().validation().warnings());
        else currentWarnings.add("Routing dataset is unavailable; import and validate the OSM graph before routing.");
        body.put("warnings", List.copyOf(currentWarnings));
        return body;
    }

    void handle(Context context) {
        boolean loaded = graphManager != null && datasetId != null && !datasetId.isBlank();
        context.status(loaded ? 200 : 503).json(initialPayload());
    }
}
