package com.pathfinderx.api;

import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.config.DatasetContext;
import com.pathfinderx.data.GeoJsonFeatureCollection;
import com.pathfinderx.dto.NearRoutePlacesRequest;
import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.service.PlaceCorridorService;
import io.javalin.http.Context;

public final class MapController {
    private final DatasetContext dataset;
    private final PlaceCorridorService placeCorridorService;

    public MapController(DatasetContext dataset) {
        this.dataset = dataset;
        this.placeCorridorService = dataset == null ? null
                : new PlaceCorridorService(dataset.graphManager(), dataset.datasetId(), dataset.places());
    }

    public void handleRoads(Context context) { write(context, dataset == null ? null : dataset.roads()); }
    public void handleBuildings(Context context) { write(context, dataset == null ? null : dataset.buildings()); }
    public void handlePlaces(Context context) { write(context, dataset == null ? null : dataset.places()); }

    public void handlePlacesNearRoute(Context context) {
        final NearRoutePlacesRequest request;
        try {
            request = context.bodyAsClass(NearRoutePlacesRequest.class);
        } catch (Exception malformedJson) {
            ApiExceptionHandler.invalidRequest(context, "Request body must be a valid route-corridor JSON object.");
            return;
        }
        try {
            context.status(200).json(placeCorridorService.find(request));
        } catch (Exception exception) {
            ApiExceptionHandler.handle(context, exception);
        }
    }

    private void write(Context context, GeoJsonFeatureCollection source) {
        if (dataset == null || source == null) {
            ApiExceptionHandler.handle(context, new RoutingException("DATASET_UNAVAILABLE", "The map dataset is not loaded."));
            return;
        }
        GraphSnapshot snapshot = dataset.graphManager().snapshot();
        GeoJsonFeatureCollection response = new GeoJsonFeatureCollection(
                "FeatureCollection", source.features(), dataset.datasetId(), snapshot.graphVersion());
        context.contentType("application/geo+json").status(200).json(response);
    }
}
