package com.wanyue.common.api;

import org.springframework.http.HttpStatus;

public class AppException extends RuntimeException {
    private final String code;
    private final HttpStatus status;

    public AppException(String code, String message, HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }

    public static AppException badRequest(String code, String message) {
        return new AppException(code, message, HttpStatus.BAD_REQUEST);
    }

    public static AppException unauthorized(String code, String message) {
        return new AppException(code, message, HttpStatus.UNAUTHORIZED);
    }

    public static AppException forbidden(String code, String message) {
        return new AppException(code, message, HttpStatus.FORBIDDEN);
    }

    public String code() {
        return code;
    }

    public HttpStatus status() {
        return status;
    }
}
