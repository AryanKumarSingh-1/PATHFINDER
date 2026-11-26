package com.pathfinderx.algorithm;

public final class RoutingException extends RuntimeException {
    private final String code;

    public RoutingException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
