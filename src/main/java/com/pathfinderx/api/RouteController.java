package com.pathfinderx.api;

import com.pathfinderx.dto.RouteRequest;
import com.pathfinderx.service.RouteService;
import io.javalin.http.Context;

public final class RouteController {
    private final RouteService routeService;

    public RouteController(RouteService routeService) {
        this.routeService = routeService;
    }

    public void handle(Context context) {
        final RouteRequest request;
        try {
            request = context.bodyAsClass(RouteRequest.class);
        } catch (Exception malformedJson) {
            ApiExceptionHandler.invalidRequest(context, "Request body must be a valid route JSON object.");
            return;
        }
        try {
            context.status(200).json(routeService.route(request));
        } catch (Exception exception) {
            ApiExceptionHandler.handle(context, exception);
        }
    }
}
