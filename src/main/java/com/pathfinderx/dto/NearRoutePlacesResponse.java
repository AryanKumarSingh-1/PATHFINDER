package com.pathfinderx.dto;

import com.pathfinderx.data.GeoJsonFeature;

import java.util.List;

public record NearRoutePlacesResponse(String type, List<GeoJsonFeature> features, double radiusMeters,
                                      int matchedPlaceCount, String datasetId, long graphVersion) {
    public NearRoutePlacesResponse {
        features = List.copyOf(features);
    }
}
