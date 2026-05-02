package com.wanyue.auth.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.AuthDtos.AuthorizeUrlResponse;
import com.wanyue.common.dto.AuthDtos.TokenResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.HexFormat;

@Service
public class WechatLoginService {
    private static final String MINI_CODE2SESSION_URL = "https://api.weixin.qq.com/sns/jscode2session";
    private static final Logger log = LoggerFactory.getLogger(WechatLoginService.class);

    private final WechatLoginProperties properties;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, ReentrantLock> openIdLocks = new ConcurrentHashMap<>();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public WechatLoginService(
            WechatLoginProperties properties,
            UserRepository userRepository,
            AuthService authService,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.authService = authService;
        this.objectMapper = objectMapper;
    }

    public AuthorizeUrlResponse authorizeUrl(String redirectUri) {
        if (properties.isMockEnabled() || properties.getAppId().isBlank()) {
            return new AuthorizeUrlResponse(properties.getH5CallbackUrl() + "?code=mock-h5-code");
        }
        String encodedRedirect = URLEncoder.encode(redirectUri, StandardCharsets.UTF_8);
        String url = UriComponentsBuilder.fromUriString("https://open.weixin.qq.com/connect/oauth2/authorize")
                .queryParam("appid", properties.getAppId())
                .queryParam("redirect_uri", encodedRedirect)
                .queryParam("response_type", "code")
                .queryParam("scope", "snsapi_userinfo")
                .queryParam("state", "wanyue")
                .build(false)
                .toUriString() + "#wechat_redirect";
        return new AuthorizeUrlResponse(url);
    }

    @Transactional
    public TokenResponse loginByCode(String code, String channel) {
        if (code == null || code.isBlank()) {
            throw AppException.badRequest(ErrorCodes.WECHAT_LOGIN_FAILED, "微信授权码不能为空");
        }
        if (!properties.isMockEnabled() && code.startsWith("mock-")) {
            throw AppException.badRequest(
                    ErrorCodes.WECHAT_LOGIN_FAILED,
                    "微信登录 code 无效，请确认小程序 uni.login 成功并返回真实 code"
            );
        }
        if (!properties.isMockEnabled() && (properties.getAppId().isBlank() || properties.getAppSecret().isBlank())) {
            throw AppException.badRequest(ErrorCodes.WECHAT_LOGIN_FAILED, "请先配置微信 AppId 和 AppSecret");
        }
        WechatIdentity identity = properties.isMockEnabled()
                ? mockIdentity(code, channel)
                : exchangeCodeForIdentity(code, channel);
        try {
            UserRecord user = resolveOrCreateWechatUser(identity);
            if (user.status() != 1) {
                throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
            }
            return authService.issueAndAudit(user, "LOGIN_WECHAT_" + channel.toUpperCase(), "WECHAT");
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("wechat login post-exchange failed, channel={}, openIdPrefix={}, exType={}, exMessage={}",
                    channel,
                    codePrefix(identity.openId()),
                    ex.getClass().getSimpleName(),
                    ex.getMessage(),
                    ex);
            throw AppException.badRequest(
                    ErrorCodes.WECHAT_LOGIN_FAILED,
                    "微信登录内部处理失败: " + compactError(ex)
            );
        }
    }

    private UserRecord resolveOrCreateWechatUser(WechatIdentity identity) {
        ReentrantLock lock = openIdLocks.computeIfAbsent(identity.openId(), key -> new ReentrantLock());
        lock.lock();
        try {
            return userRepository.findByWechatOpenId(identity.openId())
                    .orElseGet(() -> createOrLoadWechatUser(identity));
        } finally {
            lock.unlock();
            if (!lock.hasQueuedThreads()) {
                openIdLocks.remove(identity.openId(), lock);
            }
        }
    }

    private UserRecord createOrLoadWechatUser(WechatIdentity identity) {
        try {
            return userRepository.createWechatUser(identity.openId(), identity.unionId());
        } catch (Exception ex) {
            if (isWechatBindDuplicate(ex)) {
                for (int i = 0; i < 6; i++) {
                    UserRecord existingUser = userRepository.findByWechatOpenId(identity.openId()).orElse(null);
                    if (existingUser != null) {
                        return existingUser;
                    }
                    try {
                        Thread.sleep(80L);
                    } catch (InterruptedException interruptedException) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
                throw new IllegalStateException("微信账号绑定冲突后未查询到用户", ex);
            }
            throw ex;
        }
    }

    private WechatIdentity exchangeCodeForIdentity(String code, String channel) {
        if (!"mini".equalsIgnoreCase(channel)) {
            throw AppException.badRequest(ErrorCodes.WECHAT_LOGIN_FAILED, "当前仅已接入微信小程序登录");
        }
        try {
            URI uri = UriComponentsBuilder.fromUriString(MINI_CODE2SESSION_URL)
                    .queryParam("appid", properties.getAppId())
                    .queryParam("secret", properties.getAppSecret())
                    .queryParam("js_code", code)
                    .queryParam("grant_type", "authorization_code")
                    .build()
                    .toUri();
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .GET()
                    .timeout(Duration.ofSeconds(8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw AppException.badRequest(ErrorCodes.WECHAT_LOGIN_FAILED, "微信登录接口调用失败，HTTP " + response.statusCode());
            }
            WechatCode2SessionResponse body = objectMapper.readValue(response.body(), WechatCode2SessionResponse.class);
            if (body.errcode != null && body.errcode != 0) {
                String message = body.errmsg == null || body.errmsg.isBlank() ? "微信登录失败" : body.errmsg;
                throw AppException.badRequest(ErrorCodes.WECHAT_LOGIN_FAILED, "微信登录失败: " + message);
            }
            if (body.openid == null || body.openid.isBlank()) {
                throw AppException.badRequest(ErrorCodes.WECHAT_LOGIN_FAILED, "微信登录失败: 未返回 openid");
            }
            return new WechatIdentity(body.openid, body.unionid);
        } catch (AppException ex) {
            throw ex;
        } catch (HttpTimeoutException ex) {
            log.warn("wechat mini login timeout, channel={}, codePrefix={}", channel, codePrefix(code));
            throw AppException.badRequest(
                    ErrorCodes.WECHAT_LOGIN_FAILED,
                    "微信登录请求超时，请稍后重试或检查服务器到 api.weixin.qq.com 的网络连通性"
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw AppException.badRequest(ErrorCodes.WECHAT_LOGIN_FAILED, "微信登录请求被中断");
        } catch (Exception ex) {
            log.warn("wechat mini login failed, channel={}, codePrefix={}, ex={}: {}", channel, codePrefix(code), ex.getClass().getSimpleName(), ex.getMessage());
            throw AppException.badRequest(ErrorCodes.WECHAT_LOGIN_FAILED, "微信登录请求失败: " + ex.getMessage());
        }
    }

    private WechatIdentity mockIdentity(String code, String channel) {
        return new WechatIdentity(mockOpenId(code, channel), null);
    }

    private String mockOpenId(String code, String channel) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((channel + ":" + code).getBytes(StandardCharsets.UTF_8));
            return "mock_" + channel + "_" + HexFormat.of().formatHex(bytes).substring(0, 24);
        } catch (Exception ex) {
            return "mock_" + channel + "_" + Math.abs(code.hashCode());
        }
    }

    private record WechatIdentity(String openId, String unionId) {
    }

    private String codePrefix(String code) {
        if (code == null || code.isBlank()) {
            return "<empty>";
        }
        int length = Math.min(8, code.length());
        return code.substring(0, length);
    }

    private String compactError(Exception ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            return ex.getClass().getSimpleName();
        }
        String normalized = message.replace('\n', ' ').replace('\r', ' ').trim();
        return normalized.length() > 160 ? normalized.substring(0, 160) : normalized;
    }

    private boolean isWechatBindDuplicate(Exception ex) {
        if (ex instanceof DuplicateKeyException) {
            return true;
        }
        Throwable cursor = ex;
        while (cursor != null) {
            String message = cursor.getMessage();
            if (message != null) {
                String lower = message.toLowerCase();
                if (lower.contains("duplicate entry")
                        && (lower.contains("uk_user_auth_open")
                        || lower.contains("user_auth_bind")
                        || lower.contains("for key 'user_auth")
                        || lower.contains("for key \"user_auth"))) {
                    return true;
                }
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private static class WechatCode2SessionResponse {
        public String openid;
        public String unionid;
        public Integer errcode;
        public String errmsg;
    }
}
