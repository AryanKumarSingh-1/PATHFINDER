package com.pathfinderx.graph;

import java.util.List;

public record GraphValidationResult(List<String> errors, List<String> warnings, boolean haversineHeuristicSafe) {
    public GraphValidationResult {
        errors = List.copyOf(errors);
        warnings = List.copyOf(warnings);
    }

    public boolean valid() {
        return errors.isEmpty();
    }
}
