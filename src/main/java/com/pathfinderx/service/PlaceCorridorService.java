package com.pathfinderx.service;

import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.data.GeoJsonFeature;
import com.pathfinderx.data.GeoJsonFeatureCollection;
import com.pathfinderx.data.GeoJsonGeometry;
import com.pathfinderx.dto.NearRoutePlacesRequest;
import com.pathfinderx.dto.NearRoutePlacesResponse;
import com.pathfinderx.graph.GraphSnapshot;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.model.Coordinate;
import com.pathfinderx.model.Edge;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Computes POI membership against the immutable OSM place collection and Java graph edge geometry. */
public final class PlaceCorridorService {
    private static final double EARTH_RADIUS_METERS = 6_371_008.8;
    private final GraphManager graphManager;
    private final String datasetId;
    private final GeoJsonFeatureCollection places;

    public PlaceCorridorService(GraphManager graphManager, String datasetId, GeoJsonFeatureCollection places) {
        this.graphManager = graphManager;
        this.datasetId = datasetId;
        this.places = places;
    }

    public NearRoutePlacesResponse find(NearRoutePlacesRequest request) {
        if (graphManager == null || datasetId == null || places == null) {
            throw new RoutingException("DATASET_UNAVAILABLE", "The map dataset is not loaded.");
        }
        if (request == null || request.edgeIds() == null || request.edgeIds().isEmpty()) {
            throw new RoutingException("INVALID_REQUEST", "edgeIds must contain at least one known graph edge ID.");
        }
        Double radius = request.radiusMeters();
        if (radius == null || !Double.isFinite(radius) || radius < 1 || radius > 1_000) {
            throw new RoutingException("INVALID_REQUEST", "radiusMeters must be finite and between 1 and 1000 metres.");
        }

        GraphSnapshot snapshot = graphManager.snapshot();
        List<Edge> edges = new ArrayList<>();
        Set<String> uniqueEdgeIds = new HashSet<>();
        for (String edgeId : request.edgeIds()) {
            if (edgeId == null || edgeId.isBlank()) {
                throw new RoutingException("INVALID_REQUEST", "edgeIds must contain non-empty edge IDs.");
            }
            if (!uniqueEdgeIds.add(edgeId)) continue;
            Edge edge = snapshot.graph().edgesById().get(edgeId);
            if (edge == null) throw new RoutingException("EDGE_NOT_FOUND", "Edge was not found: " + edgeId);
            edges.add(edge);
        }

        List<GeoJsonFeature> matches = new ArrayList<>();
        Set<String> seenPlaceIds = new HashSet<>();
        for (GeoJsonFeature feature : places.features()) {
            Coordinate point = pointCoordinate(feature.geometry());
            if (point == null || !withinCorridor(point, edges, radius)) continue;
            Object rawId = feature.properties().get("id");
            String placeId = rawId == null ? feature.type() + ":" + feature.geometry().coordinates() : String.valueOf(rawId);
            if (seenPlaceIds.add(placeId)) matches.add(feature);
        }
        return new NearRoutePlacesResponse("FeatureCollection", matches, radius, matches.size(), datasetId,
                snapshot.graphVersion());
    }

    private boolean withinCorridor(Coordinate point, List<Edge> edges, double radiusMeters) {
        for (Edge edge : edges) {
            List<Coordinate> line = edge.geometry();
            for (int index = 1; index < line.size(); index++) {
                if (distanceToSegmentMeters(point, line.get(index - 1), line.get(index)) <= radiusMeters) return true;
            }
        }
        return false;
    }

    private double distanceToSegmentMeters(Coordinate point, Coordinate start, Coordinate end) {
        // A local equirectangular plane is accurate to substantially below a metre for these <=1 km corridors.
        double latitudeRadians = Math.toRadians(point.latitude());
        double metersPerDegreeLatitude = Math.PI * EARTH_RADIUS_METERS / 180.0;
        double metersPerDegreeLongitude = metersPerDegreeLatitude * Math.cos(latitudeRadians);
        double sx = (start.longitude() - point.longitude()) * metersPerDegreeLongitude;
        double sy = (start.latitude() - point.latitude()) * metersPerDegreeLatitude;
        double ex = (end.longitude() - point.longitude()) * metersPerDegreeLongitude;
        double ey = (end.latitude() - point.latitude()) * metersPerDegreeLatitude;
        double dx = ex - sx;
        double dy = ey - sy;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared == 0) return Math.hypot(sx, sy);
        double fraction = Math.max(0, Math.min(1, -(sx * dx + sy * dy) / lengthSquared));
        return Math.hypot(sx + fraction * dx, sy + fraction * dy);
    }

    private Coordinate pointCoordinate(GeoJsonGeometry geometry) {
        if (geometry == null || !"Point".equals(geometry.type())) return null;
        Object coordinates = geometry.coordinates();
        if (coordinates instanceof Coordinate coordinate) return coordinate;
        if (!(coordinates instanceof List<?> pair) || pair.size() < 2
                || !(pair.get(0) instanceof Number longitude) || !(pair.get(1) instanceof Number latitude)) return null;
        double lon = longitude.doubleValue();
        double lat = latitude.doubleValue();
        if (!Double.isFinite(lon) || !Double.isFinite(lat) || lon < -180 || lon > 180 || lat < -90 || lat > 90) return null;
        return new Coordinate(lon, lat);
    }
}
