package com.pathfinderx.graph;

import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Immutable directed graph with lookup maps and outgoing adjacency lists. */
public final class Graph {
    private final Map<String, Node> nodes;
    private final Map<String, Edge> edgesById;
    private final Map<String, List<Edge>> adjacency;
    private final GraphValidationResult validation;

    Graph(Map<String, Node> nodes, Map<String, Edge> edgesById, Map<String, List<Edge>> adjacency,
          GraphValidationResult validation) {
        this.nodes = Collections.unmodifiableMap(new LinkedHashMap<>(nodes));
        this.edgesById = Collections.unmodifiableMap(new LinkedHashMap<>(edgesById));
        Map<String, List<Edge>> immutableAdjacency = new LinkedHashMap<>();
        adjacency.forEach((nodeId, outgoing) -> immutableAdjacency.put(nodeId, List.copyOf(outgoing)));
        this.adjacency = Collections.unmodifiableMap(immutableAdjacency);
        this.validation = validation;
    }

    public Map<String, Node> nodes() { return nodes; }
    public Map<String, Edge> edgesById() { return edgesById; }
    public Map<String, List<Edge>> adjacency() { return adjacency; }
    public GraphValidationResult validation() { return validation; }

    public List<Edge> outgoingEdges(String nodeId) {
        return adjacency.getOrDefault(nodeId, List.of());
    }
}
