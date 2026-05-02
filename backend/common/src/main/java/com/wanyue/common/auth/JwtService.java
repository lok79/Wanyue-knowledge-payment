package com.wanyue.common.auth;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class JwtService {
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();
    private final JwtProperties properties;
    private final ObjectMapper objectMapper;

    public JwtService(JwtProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public TokenPair issue(long userId, String roleType, String loginMethod) {
        long now = Instant.now().getEpochSecond();
        String accessToken = createToken(userId, roleType, loginMethod, "access", now, now + properties.getAccessExpireSeconds());
        String refreshToken = createToken(userId, roleType, loginMethod, "refresh", now, now + properties.getRefreshExpireSeconds());
        return new TokenPair(accessToken, refreshToken, properties.getAccessExpireSeconds());
    }

    public UserPrincipal verifyAccessToken(String token) {
        Map<String, Object> payload = verify(token);
        if (!"access".equals(payload.get("typ"))) {
            throw AppException.unauthorized(ErrorCodes.TOKEN_INVALID, "Token 类型不正确");
        }
        Number exp = (Number) payload.get("exp");
        if (exp.longValue() < Instant.now().getEpochSecond()) {
            throw AppException.unauthorized(ErrorCodes.TOKEN_EXPIRED, "登录已过期，请重新登录");
        }
        return new UserPrincipal(
                Long.parseLong(String.valueOf(payload.get("sub"))),
                String.valueOf(payload.get("role")),
                payload.get("loginMethod") == null ? null : String.valueOf(payload.get("loginMethod")),
                payload.get("iat") instanceof Number ? ((Number) payload.get("iat")).longValue() : null
        );
    }

    private String createToken(long userId, String roleType, String loginMethod, String type, long issuedAt, long exp) {
        try {
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("alg", "HS256");
            header.put("typ", "JWT");
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", String.valueOf(userId));
            payload.put("role", roleType);
            payload.put("loginMethod", loginMethod);
            payload.put("typ", type);
            payload.put("iat", issuedAt);
            payload.put("exp", exp);
            String encodedHeader = encodeJson(header);
            String encodedPayload = encodeJson(payload);
            String signingInput = encodedHeader + "." + encodedPayload;
            return signingInput + "." + sign(signingInput);
        } catch (Exception ex) {
            throw AppException.unauthorized(ErrorCodes.TOKEN_INVALID, "Token 生成失败");
        }
    }

    private Map<String, Object> verify(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw AppException.unauthorized(ErrorCodes.TOKEN_INVALID, "Token 格式错误");
            }
            String signingInput = parts[0] + "." + parts[1];
            if (!MessageDigest.isEqual(sign(signingInput).getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
                throw AppException.unauthorized(ErrorCodes.TOKEN_INVALID, "Token 签名无效");
            }
            return objectMapper.readValue(URL_DECODER.decode(parts[1]), new TypeReference<>() {
            });
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.unauthorized(ErrorCodes.TOKEN_INVALID, "Token 校验失败");
        }
    }

    private String encodeJson(Map<String, Object> value) throws Exception {
        return URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(value));
    }

    private String sign(String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(properties.getSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return URL_ENCODER.encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
    }

    public record TokenPair(String accessToken, String refreshToken, long expireIn) {
    }
}
