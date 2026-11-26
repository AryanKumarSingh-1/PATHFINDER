package com.pathfinderx.dto;

import java.util.List;

public record NearRoutePlacesRequest(List<String> edgeIds, Double radiusMeters) {}
