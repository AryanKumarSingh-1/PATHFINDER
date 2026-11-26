package com.pathfinderx.dto;

import com.pathfinderx.model.Node;

public record SnapResponse(String nodeId, Node node, double snapDistanceMeters, long graphVersion) {}
