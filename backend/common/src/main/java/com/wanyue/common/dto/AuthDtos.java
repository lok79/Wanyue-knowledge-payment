package com.wanyue.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record SmsSendRequest(
            @NotBlank @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确") String mobile,
            String bizType
    ) {
    }

    public record MobileLoginRequest(
            @NotBlank @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确") String mobile,
            @NotBlank String code
    ) {
    }

    public record PasswordLoginRequest(
            @NotBlank @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确") String mobile,
            @NotBlank String password
    ) {
    }

    public record RegisterRequest(
            @NotBlank @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确") String mobile,
            @NotBlank String code,
            @NotBlank @Size(min = 6, max = 64, message = "密码长度需为 6-64 位") String password
    ) {
    }

    public record ForgetPasswordRequest(
            @NotBlank @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确") String mobile,
            @NotBlank String code,
            @NotBlank @Size(min = 6, max = 64, message = "新密码长度需为 6-64 位") String newPassword
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确") String mobile,
            String code,
            String oldPassword,
            @NotBlank @Size(min = 6, max = 64, message = "新密码长度需为 6-64 位") String newPassword
    ) {
    }

    public record WechatCodeRequest(@NotBlank String code) {
    }

    public record TokenResponse(String accessToken, String refreshToken, long expireIn) {
    }

    public record SmsSendResponse(boolean sent, int expireSeconds, int cooldownSeconds, String devCode) {
    }

    public record AuthorizeUrlResponse(String authorizeUrl) {
    }
}
