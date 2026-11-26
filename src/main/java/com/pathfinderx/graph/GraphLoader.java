package com.pathfinderx.graph;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Loads the V3 nodes.json and edges.json arrays and delegates construction to Java. */
public final class GraphLoader {
    private static final TypeReference<List<Node>> NODE_LIST = new TypeReference<>() {};
    private static final TypeReference<List<Edge>> EDGE_LIST = new TypeReference<>() {};

    private final ObjectMapper mapper;
    private final GraphBuilder builder;

    public GraphLoader(ObjectMapper mapper, GraphBuilder builder) {
        this.mapper = mapper;
        this.builder = builder;
    }

    public Graph load(Path nodesPath, Path edgesPath) throws IOException {
        List<Node> nodes = mapper.readValue(nodesPath.toFile(), NODE_LIST);
        List<Edge> edges = mapper.readValue(edgesPath.toFile(), EDGE_LIST);
        if (nodes == null || edges == null) {
            throw new GraphValidationException(List.of("nodes.json and edges.json must contain JSON arrays."));
        }
        return builder.build(nodes, edges);
    }
}
