package com.pathfinderx.dto;

public record ClosureRequest(String edgeId, Boolean closePairedDirection, Long expectedGraphVersion) {}
