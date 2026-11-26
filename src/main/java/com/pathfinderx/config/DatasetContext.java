package com.pathfinderx.config;

import com.pathfinderx.data.GeoJsonFeatureCollection;
import com.pathfinderx.graph.GraphManager;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record DatasetContext(
        GraphManager graphManager,
        String datasetId,
        Map<String, Object> metadata,
        GeoJsonFeatureCollection roads,
        GeoJsonFeatureCollection buildings,
        GeoJsonFeatureCollection places,
        GeoJsonFeatureCollection landuse) {

    public DatasetContext {
        if (graphManager == null || datasetId == null || datasetId.isBlank()) {
            throw new IllegalArgumentException("Loaded dataset graph and datasetId are required.");
        }
        metadata = Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
    }

    public List<String> healthWarnings() {
        Object validation = metadata.get("graphValidationWarnings");
        if (validation instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
