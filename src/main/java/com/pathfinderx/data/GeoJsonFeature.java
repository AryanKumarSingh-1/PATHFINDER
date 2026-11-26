package com.pathfinderx.data;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record GeoJsonFeature(String type, GeoJsonGeometry geometry, Map<String, Object> properties) {
    public GeoJsonFeature {
        properties = Collections.unmodifiableMap(new LinkedHashMap<>(properties));
    }
}
