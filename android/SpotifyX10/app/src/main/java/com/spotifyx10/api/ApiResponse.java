package com.spotifyx10.api;

public class ApiResponse {
    public final boolean success;
    public final String body;
    public final String error;

    public ApiResponse(boolean success, String body, String error) {
        this.success = success;
        this.body = body;
        this.error = error;
    }
}
