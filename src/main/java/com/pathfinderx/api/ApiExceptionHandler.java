package com.pathfinderx.api;

import com.pathfinderx.algorithm.RoutingException;
import com.pathfinderx.dto.ApiError;
import com.pathfinderx.dto.ApiErrorEnvelope;
import com.pathfinderx.graph.GraphManagerException;
import io.javalin.http.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public final class ApiExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private ApiExceptionHandler() {}

    public static void handle(Context context, Exception exception) {
        if (exception instanceof RoutingException routing) {
            context.status(statusFor(routing.code())).json(new ApiErrorEnvelope(new ApiError(
                    routing.code(), routing.getMessage(), Map.of())));
            return;
        }
        if (exception instanceof GraphManagerException graph) {
            context.status(statusFor(graph.code())).json(new ApiErrorEnvelope(new ApiError(
                    graph.code(), graph.getMessage(), Map.of("graphVersion", graph.currentGraphVersion()))));
            return;
        }
        LOGGER.error("Unhandled PATHFINDER X API error", exception);
        context.status(500).json(new ApiErrorEnvelope(new ApiError(
                "INTERNAL_ERROR", "An unexpected server error occurred.", Map.of())));
    }

    public static void invalidRequest(Context context, String message) {
        context.status(400).json(new ApiErrorEnvelope(new ApiError("INVALID_REQUEST", message, Map.of())));
    }

    private static int statusFor(String code) {
        return switch (code) {
            case "INVALID_REQUEST" -> 400;
            case "NODE_NOT_FOUND", "EDGE_NOT_FOUND" -> 404;
            case "GRAPH_VERSION_CONFLICT" -> 409;
            case "NO_ROUTE", "NO_NEARBY_NODE", "FASTEST_MODE_UNAVAILABLE" -> 422;
            case "DATASET_UNAVAILABLE" -> 503;
            default -> 500;
        };
    }
}
