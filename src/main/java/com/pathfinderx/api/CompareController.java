package com.pathfinderx.api;

import com.pathfinderx.dto.CompareRequest;
import com.pathfinderx.service.RouteComparisonService;
import io.javalin.http.Context;

public final class CompareController {
    private final RouteComparisonService comparisonService;

    public CompareController(RouteComparisonService comparisonService) { this.comparisonService = comparisonService; }

    public void handle(Context context) {
        final CompareRequest request;
        try { request = context.bodyAsClass(CompareRequest.class); }
        catch (Exception malformedJson) { ApiExceptionHandler.invalidRequest(context, "Request body must be a valid comparison JSON object."); return; }
        try { context.status(200).json(comparisonService.compare(request)); }
        catch (Exception exception) { ApiExceptionHandler.handle(context, exception); }
    }
}
