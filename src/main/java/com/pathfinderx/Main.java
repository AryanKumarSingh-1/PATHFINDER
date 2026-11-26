package com.pathfinderx;

import com.pathfinderx.config.DatasetBootstrap;
import com.pathfinderx.config.DatasetContext;
import com.pathfinderx.api.RouteController;
import com.pathfinderx.api.SnapController;
import com.pathfinderx.api.GraphController;
import com.pathfinderx.api.MapController;
import com.pathfinderx.api.CompareController;
import com.pathfinderx.api.SimulationController;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.service.RouteComparisonService;
import com.pathfinderx.service.RouteService;
import com.pathfinderx.service.SimulationService;
import com.pathfinderx.service.SnapService;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;

public final class Main {
    private Main() {}

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "7070"));
        DatasetContext dataset = DatasetBootstrap.load(Path.of("data", "processed"));
        Javalin app = createApp(dataset);
        app.start("127.0.0.1", port);
    }

    static Javalin createApp() {
        return createApp((DatasetContext) null);
    }

    static Javalin createApp(GraphManager graphManager, String datasetId) {
        return createApp(graphManager, datasetId, null);
    }

    static Javalin createApp(DatasetContext dataset) {
        return createApp(dataset == null ? null : dataset.graphManager(), dataset == null ? null : dataset.datasetId(), dataset);
    }

    private static Javalin createApp(GraphManager graphManager, String datasetId, DatasetContext dataset) {
        Path dist = Path.of("frontend", "dist").toAbsolutePath();
        HealthController healthController = new HealthController(graphManager, datasetId,
                dataset == null ? java.util.List.of() : dataset.healthWarnings());
        RouteController routeController = new RouteController(new RouteService(graphManager, datasetId));
        SnapController snapController = new SnapController(new SnapService(graphManager, SnapService.DEFAULT_MAXIMUM_SNAP_METERS));
        GraphController graphController = new GraphController(dataset);
        MapController mapController = new MapController(dataset);
        CompareController compareController = new CompareController(new RouteComparisonService(graphManager, datasetId));
        SimulationController simulationController = new SimulationController(new SimulationService(graphManager));

        return Javalin.create(config -> {
            config.routes.get("/api/health", healthController::handle);
            config.routes.get("/api/graph", graphController::handleGraph);
            config.routes.get("/api/graph/edges/{edgeId}", graphController::handleEdge);
            config.routes.get("/api/map/roads", mapController::handleRoads);
            config.routes.get("/api/map/buildings", mapController::handleBuildings);
            config.routes.get("/api/map/places", mapController::handlePlaces);
            config.routes.post("/api/map/places/near-route", mapController::handlePlacesNearRoute);
            config.routes.post("/api/route", routeController::handle);
            config.routes.post("/api/snap", snapController::handle);
            config.routes.post("/api/compare", compareController::handle);
            config.routes.get("/api/simulation/closures", simulationController::handleGet);
            config.routes.post("/api/simulation/closures", simulationController::handleClose);
            config.routes.post("/api/simulation/reset", simulationController::handleReset);

            if (Files.isDirectory(dist) && Files.isRegularFile(dist.resolve("index.html"))) {
                config.staticFiles.add(files -> {
                    files.hostedPath = "/";
                    files.directory = dist.toString();
                    files.location = Location.EXTERNAL;
                });
                config.spaRoot.addFile("/", dist.resolve("index.html").toString(), Location.EXTERNAL);
            }
        });
    }
}
