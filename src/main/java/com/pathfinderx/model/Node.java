package com.pathfinderx.model;

/** Immutable OSM or stable project intersection node. */
public record Node(String id, double lat, double lon, String name) {}
