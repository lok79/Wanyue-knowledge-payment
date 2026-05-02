package com.wanyue.auth.controller;

import com.wanyue.auth.service.AuthService;
import com.wanyue.auth.service.SmsCodeService;
import com.wanyue.auth.service.WechatLoginService;
import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.AuthDtos.AuthorizeUrlResponse;
import com.wanyue.common.dto.AuthDtos.ChangePasswordRequest;
import com.wanyue.common.dto.AuthDtos.ForgetPasswordRequest;
import com.wanyue.common.dto.AuthDtos.MobileLoginRequest;
import com.wanyue.common.dto.AuthDtos.PasswordLoginRequest;
import com.wanyue.common.dto.AuthDtos.RegisterRequest;
import com.wanyue.common.dto.AuthDtos.SmsSendRequest;
import com.wanyue.common.dto.AuthDtos.SmsSendResponse;
import com.wanyue.common.dto.AuthDtos.TokenResponse;
import com.wanyue.common.dto.AuthDtos.WechatCodeRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/v1")
public class AuthController {
    private final AuthService authService;
    private final SmsCodeService smsCodeService;
    private final WechatLoginService wechatLoginService;

    public AuthController(AuthService authService, SmsCodeService smsCodeService, WechatLoginService wechatLoginService) {
        this.authService = authService;
        this.smsCodeService = smsCodeService;
        this.wechatLoginService = wechatLoginService;
    }

    @PostMapping({"/sms/send-code", "/sms/send-login-code"})
    public ApiResponse<SmsSendResponse> sendCode(@Valid @RequestBody SmsSendRequest request) {
        return ApiResponse.ok(smsCodeService.send(request.mobile(), request.bizType()));
    }

    @PostMapping("/login/mobile")
    public ApiResponse<TokenResponse> loginByMobile(@Valid @RequestBody MobileLoginRequest request) {
        return ApiResponse.ok(authService.loginByMobile(request));
    }

    @PostMapping("/login/password")
    public ApiResponse<TokenResponse> loginByPassword(@Valid @RequestBody PasswordLoginRequest request) {
        return ApiResponse.ok(authService.loginByPassword(request));
    }

    @PostMapping("/register")
    public ApiResponse<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    @PostMapping("/forget-password")
    public ApiResponse<Void> forgetPassword(@Valid @RequestBody ForgetPasswordRequest request) {
        authService.forgetPassword(request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/password/change")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(AuthContext.currentUserId(), AuthContext.currentLoginMethodOrNull(), request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        authService.logout(AuthContext.currentUserId(), authorization.substring(7));
        return ApiResponse.ok(null);
    }

    @PostMapping("/wechat/mini/login")
    public ApiResponse<TokenResponse> wechatMiniLogin(@Valid @RequestBody WechatCodeRequest request) {
        return ApiResponse.ok(wechatLoginService.loginByCode(request.code(), "mini"));
    }

    @GetMapping("/wechat/h5/authorize-url")
    public ApiResponse<AuthorizeUrlResponse> wechatH5AuthorizeUrl(@RequestParam @NotBlank String redirectUri) {
        return ApiResponse.ok(wechatLoginService.authorizeUrl(redirectUri));
    }

    @GetMapping("/wechat/h5/callback")
    public ApiResponse<TokenResponse> wechatH5Callback(@RequestParam @NotBlank String code) {
        return ApiResponse.ok(wechatLoginService.loginByCode(code, "h5"));
    }
}
