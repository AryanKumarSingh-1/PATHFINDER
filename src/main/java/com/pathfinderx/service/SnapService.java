package com.pathfinderx.service;

import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.graph.SnapResult;
import com.pathfinderx.graph.SpatialIndex;

public final class SnapService {
    public static final double DEFAULT_MAXIMUM_SNAP_METERS = 150;
    private static final double MINIMUM_SNAP_METERS = 10;
    private static final double MAXIMUM_SNAP_METERS = 1_000;

    private final GraphManager graphManager;
    private final SpatialIndex spatialIndex;
    private final double maximumSnapMeters;

    public SnapService(GraphManager graphManager, double maximumSnapMeters) {
        if (!Double.isFinite(maximumSnapMeters) || maximumSnapMeters < MINIMUM_SNAP_METERS || maximumSnapMeters > MAXIMUM_SNAP_METERS) {
            throw new IllegalArgumentException("maximum snap distance must be between 10 and 1000 metres");
        }
        this.graphManager = graphManager;
        this.spatialIndex = graphManager == null ? null : new SpatialIndex(graphManager.snapshot().graph());
        this.maximumSnapMeters = maximumSnapMeters;
    }

    public SnapResult snap(Double lat, Double lon) {
        if (graphManager == null || spatialIndex == null) {
            throw new RoutingException("DATASET_UNAVAILABLE", "The routing dataset is not loaded.");
        }
        if (lat == null || lon == null) throw new RoutingException("INVALID_REQUEST", "lat and lon are required.");
        GraphSnapshot snapshot = graphManager.snapshot();
        SpatialIndex.Match match = spatialIndex.nearest(lat, lon, maximumSnapMeters);
        return new SnapResult(match.node().id(), match.node(), match.distanceMeters(), snapshot.graphVersion());
    }
}
