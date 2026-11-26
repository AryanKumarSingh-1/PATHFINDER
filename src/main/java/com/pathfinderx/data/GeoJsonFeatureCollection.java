package com.pathfinderx.data;

import java.util.List;

public record GeoJsonFeatureCollection(String type, List<GeoJsonFeature> features, String datasetId, long graphVersion) {
    public GeoJsonFeatureCollection {
        features = List.copyOf(features);
    }

    public GeoJsonFeatureCollection(List<GeoJsonFeature> features, String datasetId) {
        this("FeatureCollection", features, datasetId, 1);
    }
}
