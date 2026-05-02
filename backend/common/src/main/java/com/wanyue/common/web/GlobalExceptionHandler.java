package com.wanyue.common.web;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ApiResponse<Void>> handleApp(AppException ex, HttpServletRequest request) {
        if (ex.status().is5xxServerError()) {
            log.error("request failed with app exception, requestId={}, method={}, path={}, code={}, message={}",
                    RequestIdHolder.get(), request.getMethod(), request.getRequestURI(), ex.code(), ex.getMessage(), ex);
        } else {
            log.warn("request failed with app exception, requestId={}, method={}, path={}, code={}, message={}",
                    RequestIdHolder.get(), request.getMethod(), request.getRequestURI(), ex.code(), ex.getMessage());
        }
        return ResponseEntity.status(ex.status()).body(ApiResponse.error(ex.code(), ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getDefaultMessage() == null ? "参数不合法" : error.getDefaultMessage())
                .orElse("参数不合法");
        log.warn("request validation failed, requestId={}, method={}, path={}, message={}",
                RequestIdHolder.get(), request.getMethod(), request.getRequestURI(), message);
        return ResponseEntity.badRequest().body(ApiResponse.error(ErrorCodes.VALIDATION_FAILED, message));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleSystem(Exception ex, HttpServletRequest request) {
        log.error("request failed with system exception, requestId={}, method={}, path={}, exType={}, exMessage={}",
                RequestIdHolder.get(), request.getMethod(), request.getRequestURI(), ex.getClass().getSimpleName(), ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(ErrorCodes.SYSTEM_ERROR, "系统异常，请稍后重试"));
    }
}
