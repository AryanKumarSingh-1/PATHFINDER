package com.pathfinderx.graph;

public final class GraphManagerException extends RuntimeException {
    private final String code;
    private final long currentGraphVersion;

    public GraphManagerException(String code, String message, long currentGraphVersion) {
        super(message);
        this.code = code;
        this.currentGraphVersion = currentGraphVersion;
    }

    public String code() { return code; }
    public long currentGraphVersion() { return currentGraphVersion; }
}
