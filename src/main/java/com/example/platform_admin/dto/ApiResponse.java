package com.example.platform_admin.dto;

import lombok.Getter;

@Getter
public class ApiResponse {

    private final String message;
    private final Object data;
    private final boolean success;

    private ApiResponse(String message, Object data, boolean success) {
        this.message = message;
        this.data = data;
        this.success = success;
    }

    /** Success with data */
    public ApiResponse(String message, Object data) {
        this(message, data, true);
    }

    /** Success with no data */
    public ApiResponse(String message) {
        this(message, null, true);
    }

    public static ApiResponse success(String message, Object data) {
        return new ApiResponse(message, data, true);
    }

    public static ApiResponse success(String message) {
        return new ApiResponse(message, null, true);
    }

    public static ApiResponse error(String message) {
        return new ApiResponse(message, null, false);
    }
}
