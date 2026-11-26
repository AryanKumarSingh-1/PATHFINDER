package com.pathfinderx.api;

import com.pathfinderx.dto.SnapRequest;
import com.pathfinderx.dto.SnapResponse;
import com.pathfinderx.graph.SnapResult;
import com.pathfinderx.service.SnapService;
import io.javalin.http.Context;

public final class SnapController {
    private final SnapService snapService;

    public SnapController(SnapService snapService) {
        this.snapService = snapService;
    }

    public void handle(Context context) {
        final SnapRequest request;
        try {
            request = context.bodyAsClass(SnapRequest.class);
        } catch (Exception malformedJson) {
            ApiExceptionHandler.invalidRequest(context, "Request body must be a valid snap JSON object.");
            return;
        }
        try {
            SnapResult result = snapService.snap(request == null ? null : request.lat(), request == null ? null : request.lon());
            context.status(200).json(new SnapResponse(result.nodeId(), result.node(), result.snapDistanceMeters(), result.graphVersion()));
        } catch (Exception exception) {
            ApiExceptionHandler.handle(context, exception);
        }
    }
}
