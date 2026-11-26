package com.pathfinderx.graph;

import java.util.List;

public final class GraphValidationException extends IllegalArgumentException {
    private final List<String> issues;

    public GraphValidationException(List<String> issues) {
        super(String.join("; ", issues));
        this.issues = List.copyOf(issues);
    }

    public List<String> issues() {
        return issues;
    }
}
