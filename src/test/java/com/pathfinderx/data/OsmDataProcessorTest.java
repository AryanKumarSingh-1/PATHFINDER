package com.pathfinderx.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OsmDataProcessorTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void buildsJavaGraphAndSourceLinkedMapDataFromOsmXml() throws Exception {
        Path input = temporaryDirectory.resolve("mini.osm");
        Path output = temporaryDirectory.resolve("processed");
        Files.writeString(input, """
                <?xml version="1.0" encoding="UTF-8"?>
                <osm version="0.6" generator="fixture">
                  <node id="1" lat="16.450000" lon="80.500000" />
                  <node id="2" lat="16.450000" lon="80.501000"><tag k="highway" v="crossing"/><tag k="crossing" v="uncontrolled"/><tag k="crossing:markings" v="yes"/></node>
                  <node id="3" lat="16.451000" lon="80.501000" />
                  <node id="4" lat="16.451000" lon="80.502000" />
                  <node id="5" lat="16.449000" lon="80.500000" />
                  <node id="6" lat="16.449000" lon="80.500300"><tag k="amenity" v="cafe"/><tag k="name" v="Test Cafe"/></node>
                  <node id="7" lat="16.449300" lon="80.500300" />
                  <node id="8" lat="16.449300" lon="80.500000" />
                  <way id="100"><nd ref="1"/><nd ref="2"/><nd ref="3"/><tag k="highway" v="residential"/><tag k="maxspeed" v="30 mph"/><tag k="width" v="8 ft"/><tag k="lanes" v="2"/><tag k="lane_markings" v="yes"/><tag k="surface" v="asphalt"/></way>
                  <way id="101"><nd ref="2"/><nd ref="4"/><tag k="highway" v="service"/><tag k="oneway" v="-1"/></way>
                  <way id="102"><nd ref="1"/><nd ref="3"/><tag k="highway" v="footway"/></way>
                  <way id="103"><nd ref="1"/><nd ref="3"/><tag k="highway" v="service"/><tag k="access" v="private"/></way>
                  <way id="200"><nd ref="5"/><nd ref="6"/><nd ref="7"/><nd ref="8"/><nd ref="5"/><tag k="building" v="yes"/><tag k="building:levels" v="2"/></way>
                  <way id="201"><nd ref="5"/><nd ref="6"/><nd ref="7"/><nd ref="8"/><nd ref="5"/><tag k="landuse" v="residential"/></way>
                </osm>
                """);

        OsmDataProcessor.ProcessedDataset dataset = new OsmDataProcessor().process(input, output);
        ObjectMapper mapper = new ObjectMapper();
        JsonNode storedEdges = mapper.readTree(output.resolve("edges.json").toFile());
        JsonNode storedRoads = mapper.readTree(output.resolve("roads.geojson").toFile());
        JsonNode storedBuildings = mapper.readTree(output.resolve("buildings.geojson").toFile());
        JsonNode storedPlaces = mapper.readTree(output.resolve("places.geojson").toFile());

        assertEquals(4, dataset.graph().nodes().size());
        assertEquals(5, dataset.graph().edgesById().size());
        assertTrue(dataset.graph().validation().haversineHeuristicSafe());
        assertEquals(48.28032, dataset.graph().edgesById().get("osm-way-100-segment-0-forward").speedKph(), 1e-5);
        assertEquals("tagged", dataset.graph().edgesById().get("osm-way-100-segment-0-forward").speedSource());
        assertEquals("osm-node-4", dataset.graph().edgesById().get("osm-way-101-segment-0-reverse").from());
        assertEquals("osm-node-2", dataset.graph().edgesById().get("osm-way-101-segment-0-reverse").to());
        assertTrue(dataset.graph().edgesById().values().stream().noneMatch(edge -> edge.osmWayId().equals("102") || edge.osmWayId().equals("103")));
        assertEquals(3, dataset.roads().features().size());
        assertEquals(1, dataset.buildings().features().size());
        assertEquals("osm-levels", dataset.buildings().features().get(0).properties().get("heightSource"));
        assertEquals(1, dataset.places().features().size());
        assertEquals(1, dataset.landuse().features().size());
        assertEquals("100", storedEdges.get(0).path("osmWayId").asText());
        assertFalse(storedEdges.get(0).has("blocked"));
        assertFalse(storedEdges.get(0).has("closed"));
        assertEquals("FeatureCollection", storedRoads.path("type").asText());
        assertEquals(OsmDataProcessor.DATASET_ID, storedRoads.path("datasetId").asText());
        assertEquals("Polygon", storedBuildings.path("features").get(0).path("geometry").path("type").asText());
        assertEquals("Test Cafe", storedPlaces.path("features").get(0).path("properties").path("name").asText());
        assertTrue(Files.isRegularFile(output.resolve("dataset-metadata.json")));
        assertNotNull(dataset.metadata().get("speedPolicy"));
    }

    @Test
    void createsSourceTaggedVisualRoadDetailsWithoutChangingTheCoreGraphOrApiGeoJson() throws Exception {
        Path input = temporaryDirectory.resolve("tagged.osm");
        Path output = temporaryDirectory.resolve("processed");
        Files.writeString(input, """
                <?xml version="1.0" encoding="UTF-8"?>
                <osm version="0.6" generator="fixture">
                  <bounds minlon="80.49" minlat="16.44" maxlon="80.53" maxlat="16.49"/>
                  <node id="1" lat="16.450000" lon="80.500000"/>
                  <node id="2" lat="16.450000" lon="80.501000"><tag k="highway" v="crossing"/><tag k="crossing" v="uncontrolled"/><tag k="crossing:markings" v="yes"/></node>
                  <node id="3" lat="16.451000" lon="80.502000"/>
                  <node id="4" lat="16.452000" lon="80.503000"/>
                  <way id="100"><nd ref="1"/><nd ref="2"/><nd ref="3"/><tag k="highway" v="residential"/><tag k="width" v="8 ft"/><tag k="lanes" v="2"/><tag k="lane_markings" v="yes"/><tag k="surface" v="asphalt"/></way>
                  <way id="101"><nd ref="3"/><nd ref="4"/><tag k="highway" v="tertiary"/><tag k="lanes" v="2"/><tag k="lane_markings" v="no"/></way>
                </osm>
                """);

        new OsmDataProcessor().process(input, output);
        ObjectMapper mapper = new ObjectMapper();
        byte[] nodesBefore = Files.readAllBytes(output.resolve("nodes.json"));
        byte[] edgesBefore = Files.readAllBytes(output.resolve("edges.json"));
        byte[] roadsBefore = Files.readAllBytes(output.resolve("roads.geojson"));
        Path contextInput = temporaryDirectory.resolve("visual-context.osm");
        Files.writeString(contextInput, Files.readString(input).replace("</osm>",
                "<way id=\"200\"><nd ref=\"1\"/><nd ref=\"4\"/><tag k=\"highway\" v=\"tertiary\"/><tag k=\"width\" v=\"8 ft\"/><tag k=\"lanes\" v=\"2\"/><tag k=\"surface\" v=\"asphalt\"/></way>"
                        + "<way id=\"201\"><nd ref=\"1\"/><nd ref=\"2\"/><nd ref=\"3\"/><nd ref=\"1\"/><tag k=\"building\" v=\"yes\"/></way></osm>"));
        Path publicMapData = temporaryDirectory.resolve("public-map-data");
        OsmDataProcessor.VisualContextDataset context = new OsmDataProcessor().processVisualContext(contextInput, output,
                output.resolve("visual-context"), publicMapData, 5.0);

        JsonNode visualRoads = mapper.readTree(output.resolve("visual-context/roads.geojson").toFile());
        JsonNode visualBuildings = mapper.readTree(output.resolve("visual-context/buildings.geojson").toFile());
        JsonNode markings = mapper.readTree(output.resolve("visual-context/lane-markings.geojson").toFile());
        JsonNode crossings = mapper.readTree(output.resolve("visual-context/crossings.geojson").toFile());
        assertEquals(1, visualRoads.path("features").size(), "only the extra OSM context road enters this layer");
        assertEquals("osm-way-200", visualRoads.path("features").get(0).path("properties").path("id").asText());
        double roadDistanceKm = visualRoads.path("features").get(0).path("properties").path("visualDistanceKm").asDouble(Double.NaN);
        assertTrue(Double.isFinite(roadDistanceKm) && roadDistanceKm >= 0 && roadDistanceKm < 5,
                "visual context roads receive a finite display-only distance from study bounds");
        assertEquals(1, visualBuildings.path("features").size());
        double buildingDistanceKm = visualBuildings.path("features").get(0).path("properties").path("visualDistanceKm").asDouble(Double.NaN);
        assertTrue(Double.isFinite(buildingDistanceKm) && buildingDistanceKm >= 0 && buildingDistanceKm < 5,
                "visual context buildings receive a finite display-only distance from study bounds");
        assertEquals(2.4384, visualRoads.path("features").get(0).path("properties").path("width").asDouble(), 1e-5);
        assertEquals(1, markings.path("features").size(), "only lane_markings=yes is rendered");
        assertEquals("osm-way-100", markings.path("features").get(0).path("properties").path("id").asText());
        assertEquals(2, markings.path("features").get(0).path("properties").path("lanes").asDouble());
        assertEquals(2.4384, markings.path("features").get(0).path("properties").path("width").asDouble(), 1e-5);
        assertEquals(1, crossings.path("features").size());
        assertEquals("yes", crossings.path("features").get(0).path("properties").path("crossingMarkings").asText());
        assertTrue(crossings.path("features").get(0).path("properties").path("visualDistanceKm").isNumber());
        assertEquals(1, context.metadata().get("laneMarkedRoadWayCount"));
        assertEquals(1, context.metadata().get("crossingNodeCount"));
        assertTrue(Files.isRegularFile(publicMapData.resolve("visual-context/lane-markings.geojson")));
        assertTrue(Files.isRegularFile(publicMapData.resolve("visual-context/crossings.geojson")));
        assertTrue(java.util.Arrays.equals(nodesBefore, Files.readAllBytes(output.resolve("nodes.json"))));
        assertTrue(java.util.Arrays.equals(edgesBefore, Files.readAllBytes(output.resolve("edges.json"))));
        assertTrue(java.util.Arrays.equals(roadsBefore, Files.readAllBytes(output.resolve("roads.geojson"))));
        assertFalse(mapper.readTree(output.resolve("roads.geojson").toFile()).path("features").get(0)
                .path("properties").has("laneMarkings"), "the frozen map API shape is unchanged");
    }
}
