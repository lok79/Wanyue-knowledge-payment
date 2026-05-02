package com.wanyue.common.api;

import com.wanyue.common.web.RequestIdHolder;

public record ApiResponse<T>(
        String code,
        String message,
        T data,
        String requestId,
        long timestamp
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>("0", "ok", data, RequestIdHolder.get(), System.currentTimeMillis());
    }

    public static <T> ApiResponse<T> error(String code, String message) {
        return new ApiResponse<>(code, message, null, RequestIdHolder.get(), System.currentTimeMillis());
    }
}
