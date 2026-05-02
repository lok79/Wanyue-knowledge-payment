package com.wanyue.auth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.auth.JwtService;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.TokenRepository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.AuthDtos.ChangePasswordRequest;
import com.wanyue.common.dto.AuthDtos.ForgetPasswordRequest;
import com.wanyue.common.dto.AuthDtos.MobileLoginRequest;
import com.wanyue.common.dto.AuthDtos.PasswordLoginRequest;
import com.wanyue.common.dto.AuthDtos.RegisterRequest;
import com.wanyue.common.dto.AuthDtos.TokenResponse;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;

@Service
public class AuthService {
    private static final long MOBILE_LOGIN_PASSWORD_CHANGE_SMS_BYPASS_SECONDS = 60L;
    private final UserRepository userRepository;
    private final TokenRepository tokenRepository;
    private final AuditRepository auditRepository;
    private final SmsCodeService smsCodeService;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    public AuthService(
            UserRepository userRepository,
            TokenRepository tokenRepository,
            AuditRepository auditRepository,
            SmsCodeService smsCodeService,
            JwtService jwtService,
            PasswordEncoder passwordEncoder,
            ObjectMapper objectMapper
    ) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.auditRepository = auditRepository;
        this.smsCodeService = smsCodeService;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TokenResponse loginByMobile(MobileLoginRequest request) {
        smsCodeService.verify(request.mobile(), request.code(), "login");
        UserRecord user = userRepository.findByMobile(request.mobile())
                .orElseGet(() -> userRepository.createMobileUser(request.mobile(), null));
        ensureEnabled(user);
        return issueAndAudit(user, "LOGIN_MOBILE", "MOBILE_CODE");
    }

    @Transactional
    public TokenResponse loginByPassword(PasswordLoginRequest request) {
        UserRecord user = userRepository.findByMobile(request.mobile())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.PASSWORD_INVALID, "手机号或密码错误"));
        ensureEnabled(user);
        if (user.passwordHash() == null || !passwordEncoder.matches(request.password(), user.passwordHash())) {
            throw AppException.badRequest(ErrorCodes.PASSWORD_INVALID, "手机号或密码错误");
        }
        return issueAndAudit(user, "LOGIN_PASSWORD", "PASSWORD");
    }

    @Transactional
    public TokenResponse register(RegisterRequest request) {
        smsCodeService.verify(request.mobile(), request.code(), "register");
        if (userRepository.findByMobile(request.mobile()).isPresent()) {
            throw AppException.badRequest(ErrorCodes.MOBILE_REGISTERED, "手机号已注册");
        }
        UserRecord user = userRepository.createMobileUser(request.mobile(), passwordEncoder.encode(request.password()));
        return issueAndAudit(user, "REGISTER", "PASSWORD");
    }

    @Transactional
    public void forgetPassword(ForgetPasswordRequest request) {
        smsCodeService.verify(request.mobile(), request.code(), "forget-password");
        UserRecord user = userRepository.findByMobile(request.mobile())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        ensureEnabled(user);
        userRepository.updatePassword(user.id(), passwordEncoder.encode(request.newPassword()));
        auditRepository.record(user.id(), "FORGET_PASSWORD", "USER", String.valueOf(user.id()), null, safeJson(Map.of("mobile", request.mobile())), RequestIdHolder.get());
    }

    @Transactional
    public void changePassword(long userId, String loginMethod, ChangePasswordRequest request) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        ensureEnabled(user);
        if (user.mobile() == null || user.mobile().isBlank()) {
            throw AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "当前账号未绑定手机号");
        }
        if (!user.mobile().equals(request.mobile())) {
            throw AppException.badRequest(ErrorCodes.CAPTCHA_INVALID, "请验证当前绑定手机号");
        }
        boolean requireSmsVerification = true;
        Long loginAtEpochSeconds = com.wanyue.common.auth.AuthContext.currentLoginAtEpochSecondsOrNull();
        if ("MOBILE_CODE".equalsIgnoreCase(loginMethod) && loginAtEpochSeconds != null) {
            long elapsedSeconds = Instant.now().getEpochSecond() - loginAtEpochSeconds;
            requireSmsVerification = elapsedSeconds > MOBILE_LOGIN_PASSWORD_CHANGE_SMS_BYPASS_SECONDS;
        }
        if (requireSmsVerification) {
            if (request.code() == null || request.code().isBlank()) {
                throw AppException.badRequest(ErrorCodes.CAPTCHA_INVALID, "请输入短信验证码");
            }
            smsCodeService.verify(request.mobile(), request.code(), "change-password");
        }
        boolean hasPassword = user.passwordHash() != null && !user.passwordHash().isBlank();
        boolean requireOldPassword = hasPassword && "PASSWORD".equalsIgnoreCase(loginMethod);
        if (requireOldPassword) {
            if (request.oldPassword() == null || request.oldPassword().isBlank()
                    || user.passwordHash() == null
                    || !passwordEncoder.matches(request.oldPassword(), user.passwordHash())) {
                throw AppException.badRequest(ErrorCodes.PASSWORD_INVALID, "旧密码错误");
            }
        }
        userRepository.updatePassword(user.id(), passwordEncoder.encode(request.newPassword()));
        auditRepository.record(
                user.id(),
                "CHANGE_PASSWORD",
                "USER",
                String.valueOf(user.id()),
                null,
                safeJson(Map.of("mobile", request.mobile(), "loginMethod", loginMethod == null ? "UNKNOWN" : loginMethod)),
                RequestIdHolder.get()
        );
    }

    @Transactional
    public void logout(long userId, String accessToken) {
        tokenRepository.revokeAccessToken(userId, accessToken);
        auditRepository.record(userId, "LOGOUT", "USER", String.valueOf(userId), null, safeJson(Map.of("userId", userId)), RequestIdHolder.get());
    }

    public TokenResponse issueAndAudit(UserRecord user, String action, String loginMethod) {
        userRepository.updateLastLoginAt(user.id());
        JwtService.TokenPair tokenPair = jwtService.issue(user.id(), user.roleType(), loginMethod);
        tokenRepository.save(user.id(), tokenPair.accessToken(), tokenPair.refreshToken(), LocalDateTime.now().plusSeconds(tokenPair.expireIn()));
        auditRepository.record(
                user.id(),
                action,
                "USER",
                String.valueOf(user.id()),
                null,
                safeJson(Map.of("userId", user.id(), "roleType", user.roleType(), "loginMethod", loginMethod)),
                RequestIdHolder.get()
        );
        return new TokenResponse(tokenPair.accessToken(), tokenPair.refreshToken(), tokenPair.expireIn());
    }

    private void ensureEnabled(UserRecord user) {
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
