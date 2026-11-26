package com.pathfinderx.service;

import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.data.GeoJsonFeature;
import com.pathfinderx.data.GeoJsonFeatureCollection;
import com.pathfinderx.data.GeoJsonGeometry;
import com.pathfinderx.dto.NearRoutePlacesRequest;
import com.pathfinderx.graph.Graph;
import com.pathfinderx.graph.GraphBuilder;
import com.pathfinderx.graph.GraphManager;
import com.pathfinderx.graph.GraphValidator;
import com.pathfinderx.model.Coordinate;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class PlaceCorridorServiceTest {
    private static final String DATASET = "test-osm";
    private static final double LATITUDE_DEGREES_PER_100_METERS = 100.0 / 111_195.0;

    @Test
    void checksDistanceAgainstEverySegmentOfTheRoutePolyline() {
        PlaceCorridorService service = service(List.of(edge("edge-a", "a", "b", List.of(
                coordinate(0, 0), coordinate(0.001, 0), coordinate(0.001, 0.001)))), List.of(
                poi("near-first-segment", 0.0005, LATITUDE_DEGREES_PER_100_METERS * 0.5),
                poi("near-second-segment", 0.001 + LATITUDE_DEGREES_PER_100_METERS * 0.5, 0.0005),
                poi("outside", -0.0005, LATITUDE_DEGREES_PER_100_METERS * 1.2)));

        var response = service.find(new NearRoutePlacesRequest(List.of("edge-a"), 100.0));

        assertEquals(List.of("near-first-segment", "near-second-segment"),
                response.features().stream().map(feature -> String.valueOf(feature.properties().get("id"))).toList());
    }

    @Test
    void returnsMatchingPlaceOnlyOnceAcrossDuplicateEdgesAndFeatures() {
        List<Coordinate> line = List.of(coordinate(0, 0), coordinate(0.001, 0));
        GeoJsonFeature samePoi = poi("shared-place", 0.0005, 0.0001);
        PlaceCorridorService service = service(List.of(edge("edge-a", "a", "b", line),
                edge("edge-b", "c", "d", line)), List.of(samePoi, samePoi));

        var response = service.find(new NearRoutePlacesRequest(List.of("edge-a", "edge-b", "edge-a"), 250.0));

        assertEquals(1, response.matchedPlaceCount());
        assertEquals(1, response.features().size());
    }

    @Test
    void supportsAValidCorridorWithNoPlaces() {
        PlaceCorridorService service = service(List.of(edge("edge-a", "a", "b", List.of(
                coordinate(0, 0), coordinate(0.001, 0)))), List.of());

        var response = service.find(new NearRoutePlacesRequest(List.of("edge-a"), 250.0));

        assertEquals("FeatureCollection", response.type());
        assertEquals(0, response.matchedPlaceCount());
        assertEquals(250.0, response.radiusMeters());
        assertEquals(DATASET, response.datasetId());
        assertEquals(1, response.graphVersion());
    }

    @Test
    void rejectsMissingEmptyAndOutOfRangeRadii() {
        PlaceCorridorService service = service(List.of(edge("edge-a", "a", "b", List.of(
                coordinate(0, 0), coordinate(0.001, 0)))), List.of());
        for (Double radius : new Double[]{null, 0.0, -1.0, 1_001.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            RoutingException error = assertThrows(RoutingException.class,
                    () -> service.find(new NearRoutePlacesRequest(List.of("edge-a"), radius)));
            assertEquals("INVALID_REQUEST", error.code());
        }
    }

    @Test
    void rejectsEmptyEdgeListsAndUnknownEdgeIds() {
        PlaceCorridorService service = service(List.of(edge("edge-a", "a", "b", List.of(
                coordinate(0, 0), coordinate(0.001, 0)))), List.of());

        RoutingException empty = assertThrows(RoutingException.class,
                () -> service.find(new NearRoutePlacesRequest(List.of(), 250.0)));
        RoutingException unknown = assertThrows(RoutingException.class,
                () -> service.find(new NearRoutePlacesRequest(List.of("missing-edge"), 250.0)));

        assertEquals("INVALID_REQUEST", empty.code());
        assertEquals("EDGE_NOT_FOUND", unknown.code());
    }

    private PlaceCorridorService service(List<Edge> edges, List<GeoJsonFeature> features) {
        java.util.Map<String, Node> nodesById = new java.util.LinkedHashMap<>();
        for (Edge edge : edges) {
            Coordinate start = edge.geometry().get(0);
            Coordinate end = edge.geometry().get(edge.geometry().size() - 1);
            nodesById.put(edge.from(), new Node(edge.from(), start.latitude(), start.longitude(), null));
            nodesById.put(edge.to(), new Node(edge.to(), end.latitude(), end.longitude(), null));
        }
        List<Node> nodes = List.copyOf(nodesById.values());
        Graph graph = new GraphBuilder(new GraphValidator()).build(nodes, edges);
        return new PlaceCorridorService(new GraphManager(graph), DATASET,
                new GeoJsonFeatureCollection(features, DATASET));
    }

    private static Edge edge(String id, String from, String to, List<Coordinate> geometry) {
        double distance = geometry.size() - 1;
        return new Edge(id, from, to, distance, null, null, "residential", null, false,
                null, id, geometry, "osm-way-" + id);
    }

    private static Coordinate coordinate(double longitude, double latitude) {
        return new Coordinate(longitude, latitude);
    }

    private static GeoJsonFeature poi(String id, double longitude, double latitude) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("id", id);
        properties.put("name", id);
        properties.put("category", "amenity");
        return new GeoJsonFeature("Feature", new GeoJsonGeometry("Point", coordinate(longitude, latitude)), properties);
    }
}
