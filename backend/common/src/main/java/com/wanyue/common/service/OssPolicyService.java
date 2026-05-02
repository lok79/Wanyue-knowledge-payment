package com.wanyue.common.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.FileDtos.OssPolicyRequest;
import com.wanyue.common.dto.FileDtos.OssPolicyResponse;
import com.wanyue.common.storage.OssProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class OssPolicyService {
    private static final DateTimeFormatter OSS_EXPIRE_FORMATTER = DateTimeFormatter.ISO_INSTANT.withZone(ZoneOffset.UTC);
    private static final List<String> ALLOWED_IMAGE_EXTENSIONS = List.of("jpg", "jpeg", "png", "webp", "gif");

    private final OssProperties ossProperties;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public OssPolicyService(OssProperties ossProperties, UserRepository userRepository, ObjectMapper objectMapper) {
        this.ossProperties = ossProperties;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    public OssPolicyResponse createImagePolicy(long userId, OssPolicyRequest request) {
        requireConfigured();
        requireActiveUser(userId);
        String extension = extractExtension(request.fileName());
        if (!ALLOWED_IMAGE_EXTENSIONS.contains(extension)) {
            throw AppException.badRequest(ErrorCodes.FILE_TYPE_NOT_ALLOWED, "当前仅支持 jpg/jpeg/png/webp/gif 图片上传");
        }
        String scene = sanitizeScene(request.scene());
        Instant expireAt = Instant.now().plusSeconds(Math.max(60, ossProperties.getPolicyExpireSeconds()));
        String objectKey = buildObjectKey(scene, userId, extension);
        String successActionStatus = "200";
        String policy = encodePolicy(expireAt, objectKey, successActionStatus);
        return new OssPolicyResponse(
                resolveUploadHost(),
                ossProperties.getBucket().trim(),
                objectKey,
                ossProperties.getAccessKeyId().trim(),
                policy,
                sign(policy),
                successActionStatus,
                expireAt.toEpochMilli(),
                ossProperties.getMaxFileSizeBytes(),
                resolvePublicUrl(objectKey)
        );
    }

    private void requireConfigured() {
        if (isBlank(ossProperties.getEndpoint())
                || isBlank(ossProperties.getBucket())
                || isBlank(ossProperties.getAccessKeyId())
                || isBlank(ossProperties.getAccessKeySecret())) {
            throw AppException.badRequest(ErrorCodes.OSS_NOT_CONFIGURED, "OSS 上传能力未完成配置，请联系管理员");
        }
    }

    private void requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
    }

    private String sanitizeScene(String scene) {
        String normalized = scene == null ? "" : scene.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        if (normalized.isBlank()) {
            throw AppException.badRequest(ErrorCodes.FILE_NAME_INVALID, "上传场景不能为空");
        }
        if (!normalized.matches("[a-z0-9-]{2,64}")) {
            throw AppException.badRequest(ErrorCodes.FILE_NAME_INVALID, "上传场景仅支持小写字母、数字和短横线");
        }
        return normalized;
    }

    private String extractExtension(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw AppException.badRequest(ErrorCodes.FILE_NAME_INVALID, "文件名不能为空");
        }
        String normalized = fileName.replace("\\", "/");
        int dotIndex = normalized.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == normalized.length() - 1) {
            throw AppException.badRequest(ErrorCodes.FILE_NAME_INVALID, "文件扩展名缺失");
        }
        return normalized.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
    }

    private String buildObjectKey(String scene, long userId, String extension) {
        Instant now = Instant.now();
        String datePath = DateTimeFormatter.ofPattern("yyyy/MM/dd").withZone(ZoneOffset.UTC).format(now);
        return "%s/%s/u%d/%s.%s".formatted(
                trimSlashes(ossProperties.getDirPrefix()),
                scene + "/" + datePath,
                userId,
                UUID.randomUUID().toString().replace("-", ""),
                extension
        );
    }

    private String encodePolicy(Instant expireAt, String objectKey, String successActionStatus) {
        try {
            Map<String, Object> policy = new LinkedHashMap<>();
            policy.put("expiration", OSS_EXPIRE_FORMATTER.format(expireAt));
            policy.put("conditions", List.of(
                    Map.of("bucket", ossProperties.getBucket().trim()),
                    Map.of("key", objectKey),
                    Map.of("success_action_status", successActionStatus),
                    List.of("content-length-range", 0, ossProperties.getMaxFileSizeBytes())
            ));
            return Base64.getEncoder().encodeToString(objectMapper.writeValueAsBytes(policy));
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.SYSTEM_ERROR, "OSS 签名生成失败");
        }
    }

    private String sign(String policy) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(ossProperties.getAccessKeySecret().trim().getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
            return Base64.getEncoder().encodeToString(mac.doFinal(policy.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.SYSTEM_ERROR, "OSS 签名生成失败");
        }
    }

    private String resolveUploadHost() {
        String endpoint = ossProperties.getEndpoint().trim();
        if (endpoint.startsWith("http://") || endpoint.startsWith("https://")) {
            return endpoint;
        }
        return "https://%s.%s".formatted(ossProperties.getBucket().trim(), trimSlashes(endpoint));
    }

    private String resolvePublicUrl(String objectKey) {
        String base = isBlank(ossProperties.getPublicBaseUrl()) ? resolveUploadHost() : ossProperties.getPublicBaseUrl().trim();
        return trimTrailingSlash(base) + "/" + objectKey;
    }

    private String trimSlashes(String value) {
        String normalized = value == null ? "" : value.trim();
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized.isBlank() ? "wanyue" : normalized;
    }

    private String trimTrailingSlash(String value) {
        String normalized = value == null ? "" : value.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
