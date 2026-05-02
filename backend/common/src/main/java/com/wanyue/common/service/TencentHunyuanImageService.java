package com.wanyue.common.service;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PutObjectRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.storage.OssProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class TencentHunyuanImageService {
    private static final String API_HOST = "aiart.tencentcloudapi.com";
    private static final String API_ENDPOINT = "https://" + API_HOST;
    private static final String API_SERVICE = "aiart";
    private static final String CONTENT_TYPE = "application/json; charset=utf-8";
    private static final String ALGORITHM = "TC3-HMAC-SHA256";
    private static final DateTimeFormatter UTC_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd")
            .withZone(ZoneOffset.UTC);

    private final TencentHunyuanProperties hunyuanProperties;
    private final OssProperties ossProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public TencentHunyuanImageService(
            TencentHunyuanProperties hunyuanProperties,
            OssProperties ossProperties,
            ObjectMapper objectMapper
    ) {
        this.hunyuanProperties = hunyuanProperties;
        this.ossProperties = ossProperties;
        this.objectMapper = objectMapper;
    }

    public boolean configured() {
        return hunyuanProperties.configured();
    }

    public String generateAvatarAndPersist(long userId, String prompt, String style) {
        if (!configured()) {
            throw AppException.badRequest(ErrorCodes.AI_AVATAR_CONFIG_INVALID, "腾讯混元未配置，请补充 SecretId/SecretKey");
        }
        String finalPrompt = buildPrompt(prompt, style);
        String sourceUrl = callTextToImageLite(finalPrompt);
        return uploadToOss(userId, sourceUrl);
    }

    private String callTextToImageLite(String prompt) {
        try {
            String action = normalizeOrDefault(hunyuanProperties.getAction(), "TextToImageLite");
            String version = normalizeOrDefault(hunyuanProperties.getVersion(), "2022-12-29");
            String region = normalizeOrDefault(hunyuanProperties.getRegion(), "ap-guangzhou");

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("Prompt", prompt);
            payload.put("RspImgType", "url");
            payload.put("Resolution", normalizeOrDefault(hunyuanProperties.getResolution(), "1024:1024"));
            payload.put("LogoAdd", Math.max(hunyuanProperties.getLogoAdd(), 0));
            String requestBody = objectMapper.writeValueAsString(payload);

            long timestamp = Instant.now().getEpochSecond();
            String date = UTC_DATE_FORMATTER.format(Instant.ofEpochSecond(timestamp));
            String authorization = buildAuthorization(action, requestBody, timestamp, date);

            HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(API_ENDPOINT))
                    .timeout(Duration.ofSeconds(Math.max(10, hunyuanProperties.getRequestTimeoutSeconds())))
                    .header("Authorization", authorization)
                    .header("Content-Type", CONTENT_TYPE)
                    .header("X-TC-Action", action)
                    .header("X-TC-Version", version)
                    .header("X-TC-Timestamp", String.valueOf(timestamp))
                    .header("X-TC-Region", region)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8));

            String token = normalizeOrDefault(hunyuanProperties.getToken(), "");
            if (!token.isBlank()) {
                requestBuilder.header("X-TC-Token", token);
            }

            HttpResponse<String> response = httpClient.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw AppException.badRequest(ErrorCodes.AI_AVATAR_PROVIDER_FAILED, "腾讯混元请求失败: HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode responseNode = root.path("Response");
            if (responseNode.hasNonNull("Error")) {
                JsonNode errorNode = responseNode.path("Error");
                String code = errorNode.path("Code").asText("UNKNOWN");
                String message = errorNode.path("Message").asText("请求失败");
                throw AppException.badRequest(ErrorCodes.AI_AVATAR_PROVIDER_FAILED, "腾讯混元返回错误: " + code + " - " + message);
            }

            String imageUrl = responseNode.path("ResultImage").asText("");
            if (imageUrl.isBlank()) {
                throw AppException.badRequest(ErrorCodes.AI_AVATAR_PROVIDER_FAILED, "腾讯混元未返回图片地址");
            }
            return imageUrl;
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.AI_AVATAR_PROVIDER_FAILED, "腾讯混元调用失败: " + ex.getMessage());
        }
    }

    private String uploadToOss(long userId, String sourceUrl) {
        ensureOssConfigured();
        try {
            HttpResponse<byte[]> imageResponse = httpClient.send(
                    HttpRequest.newBuilder()
                            .uri(URI.create(sourceUrl))
                            .timeout(Duration.ofSeconds(Math.max(10, hunyuanProperties.getRequestTimeoutSeconds())))
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofByteArray()
            );
            if (imageResponse.statusCode() < 200 || imageResponse.statusCode() >= 300 || imageResponse.body() == null || imageResponse.body().length == 0) {
                throw AppException.badRequest(ErrorCodes.AI_AVATAR_PROVIDER_FAILED, "混元图片下载失败");
            }
            byte[] imageBytes = imageResponse.body();
            String extension = detectImageExtension(imageResponse.headers().firstValue("Content-Type").orElse(""));
            String objectKey = buildAvatarObjectKey(userId, extension);
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(imageBytes.length);
            metadata.setContentType("image/" + extension);
            OSS ossClient = new OSSClientBuilder().build(
                    normalizeOssEndpoint(),
                    ossProperties.getAccessKeyId().trim(),
                    ossProperties.getAccessKeySecret().trim()
            );
            try {
                PutObjectRequest request = new PutObjectRequest(
                        ossProperties.getBucket().trim(),
                        objectKey,
                        new ByteArrayInputStream(imageBytes),
                        metadata
                );
                ossClient.putObject(request);
            } finally {
                ossClient.shutdown();
            }
            return resolvePublicUrl(objectKey);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.AI_AVATAR_PROVIDER_FAILED, "头像落盘失败: " + ex.getMessage());
        }
    }

    private String buildPrompt(String prompt, String style) {
        String promptPart = normalizeOrDefault(prompt, "").trim();
        String stylePart = normalizeOrDefault(style, "").trim();
        StringBuilder builder = new StringBuilder();
        builder.append("头像，单人正脸半身，干净背景，光线柔和，适合知识付费学习社区，细节自然，写实但亲和");
        if (!stylePart.isBlank()) {
            builder.append("，风格：").append(stylePart);
        }
        if (!promptPart.isBlank()) {
            builder.append("，补充要求：").append(promptPart);
        }
        return builder.toString();
    }

    private String buildAuthorization(String action, String body, long timestamp, String date) throws Exception {
        String signedHeaders = "content-type;host;x-tc-action";
        String canonicalHeaders = "content-type:" + CONTENT_TYPE + "\n"
                + "host:" + API_HOST + "\n"
                + "x-tc-action:" + action.toLowerCase(Locale.ROOT) + "\n";
        String hashedRequestPayload = sha256Hex(body);
        String canonicalRequest = "POST\n/\n\n" + canonicalHeaders + "\n" + signedHeaders + "\n" + hashedRequestPayload;
        String credentialScope = date + "/" + API_SERVICE + "/tc3_request";
        String stringToSign = ALGORITHM + "\n" + timestamp + "\n" + credentialScope + "\n" + sha256Hex(canonicalRequest);

        byte[] secretDate = hmacSha256(("TC3" + hunyuanProperties.getSecretKey().trim()).getBytes(StandardCharsets.UTF_8), date);
        byte[] secretService = hmacSha256(secretDate, API_SERVICE);
        byte[] secretSigning = hmacSha256(secretService, "tc3_request");
        String signature = HexFormat.of().formatHex(hmacSha256(secretSigning, stringToSign));

        return ALGORITHM
                + " Credential=" + hunyuanProperties.getSecretId().trim() + "/" + credentialScope
                + ", SignedHeaders=" + signedHeaders
                + ", Signature=" + signature;
    }

    private byte[] hmacSha256(byte[] key, String message) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
    }

    private String sha256Hex(String source) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(source.getBytes(StandardCharsets.UTF_8)));
    }

    private void ensureOssConfigured() {
        if (isBlank(ossProperties.getEndpoint())
                || isBlank(ossProperties.getBucket())
                || isBlank(ossProperties.getAccessKeyId())
                || isBlank(ossProperties.getAccessKeySecret())) {
            throw AppException.badRequest(ErrorCodes.OSS_NOT_CONFIGURED, "OSS 未配置，无法保存混元头像");
        }
    }

    private String buildAvatarObjectKey(long userId, String extension) {
        String datePath = DateTimeFormatter.ofPattern("yyyy/MM/dd").withZone(ZoneOffset.UTC).format(Instant.now());
        return "%s/ai-avatar/%s/u%d/%s.%s".formatted(
                trimSlashes(ossProperties.getDirPrefix()),
                datePath,
                userId,
                UUID.randomUUID().toString().replace("-", ""),
                extension
        );
    }

    private String detectImageExtension(String contentType) {
        String normalized = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (normalized.contains("png")) {
            return "png";
        }
        if (normalized.contains("webp")) {
            return "webp";
        }
        if (normalized.contains("gif")) {
            return "gif";
        }
        return "jpg";
    }

    private String normalizeOssEndpoint() {
        String endpoint = normalizeOrDefault(ossProperties.getEndpoint(), "");
        if (endpoint.startsWith("http://") || endpoint.startsWith("https://")) {
            return endpoint;
        }
        return "https://" + endpoint;
    }

    private String resolvePublicUrl(String objectKey) {
        String base = normalizeOrDefault(ossProperties.getPublicBaseUrl(), "");
        if (base.isBlank()) {
            String endpoint = normalizeOrDefault(ossProperties.getEndpoint(), "");
            if (endpoint.startsWith("http://") || endpoint.startsWith("https://")) {
                base = endpoint;
            } else {
                base = "https://" + ossProperties.getBucket().trim() + "." + trimSlashes(endpoint);
            }
        }
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/" + objectKey;
    }

    private String trimSlashes(String value) {
        String normalized = normalizeOrDefault(value, "").trim();
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized.isBlank() ? "wanyue" : normalized;
    }

    private String normalizeOrDefault(String value, String defaultValue) {
        return value == null ? defaultValue : value;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
