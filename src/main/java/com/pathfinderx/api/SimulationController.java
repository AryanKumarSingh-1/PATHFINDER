package com.pathfinderx.api;

import com.pathfinderx.dto.ClosureRequest;
import com.pathfinderx.dto.ResetClosuresRequest;
import com.pathfinderx.service.SimulationService;
import io.javalin.http.Context;

public final class SimulationController {
    private final SimulationService simulationService;

    public SimulationController(SimulationService simulationService) { this.simulationService = simulationService; }

    public void handleGet(Context context) {
        try { context.status(200).json(simulationService.current()); }
        catch (Exception exception) { ApiExceptionHandler.handle(context, exception); }
    }

    public void handleClose(Context context) {
        final ClosureRequest request;
        try { request = context.bodyAsClass(ClosureRequest.class); }
        catch (Exception malformedJson) { ApiExceptionHandler.invalidRequest(context, "Request body must be a valid closure JSON object."); return; }
        try { context.status(200).json(simulationService.close(request)); }
        catch (Exception exception) { ApiExceptionHandler.handle(context, exception); }
    }

    public void handleReset(Context context) {
        final ResetClosuresRequest request;
        try { request = context.bodyAsClass(ResetClosuresRequest.class); }
        catch (Exception malformedJson) { ApiExceptionHandler.invalidRequest(context, "Request body must be a valid closure reset JSON object."); return; }
        try { context.status(200).json(simulationService.reset(request)); }
        catch (Exception exception) { ApiExceptionHandler.handle(context, exception); }
    }
}
