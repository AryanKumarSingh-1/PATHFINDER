package com.pathfinderx.graph;

import com.pathfinderx.model.Edge;
import com.pathfinderx.model.Node;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds the directed adjacency representation after validating the source records. */
public final class GraphBuilder {
    private final GraphValidator validator;

    public GraphBuilder(GraphValidator validator) {
        this.validator = validator;
    }

    public Graph build(List<Node> nodes, List<Edge> edges) {
        GraphValidationResult report = validator.validate(nodes, edges);
        if (!report.valid()) throw new GraphValidationException(report.errors());

        Map<String, Node> nodesById = new LinkedHashMap<>();
        Map<String, Edge> edgesById = new LinkedHashMap<>();
        Map<String, List<Edge>> adjacency = new LinkedHashMap<>();
        for (Node node : nodes) {
            nodesById.put(node.id(), node);
            adjacency.put(node.id(), new ArrayList<>());
        }
        for (Edge edge : edges) {
            edgesById.put(edge.id(), edge);
            adjacency.get(edge.from()).add(edge);
        }
        return new Graph(nodesById, edgesById, adjacency, report);
    }
}
