package com.pathfinderx.dto;

public record RouteRequest(String sourceNodeId, String destinationNodeId, String algorithm, String costMode) {}
