package com.pathfinderx.graph;

import com.pathfinderx.model.Node;

public record SnapResult(String nodeId, Node node, double snapDistanceMeters, long graphVersion) {}
