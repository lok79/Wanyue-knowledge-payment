package com.wanyue.common.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Component
public class WechatPlatformCertificateService {
    private static final Logger log = LoggerFactory.getLogger(WechatPlatformCertificateService.class);
    private static final String API_BASE = "https://api.mch.weixin.qq.com";

    private final WechatPayProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private volatile PrivateKey cachedPrivateKey;

    public WechatPlatformCertificateService(WechatPayProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public boolean canAutoDownload() {
        return properties.isAutoDownloadPlatformCertificates()
                && properties.configured()
                && properties.getPlatformCertificateCachePath() != null
                && !properties.getPlatformCertificateCachePath().isBlank();
    }

    public void refreshAndPersist() {
        if (!canAutoDownload()) {
            return;
        }
        try {
            List<CachedPlatformCertificate> certificates = downloadPlatformCertificates();
            writeCache(certificates);
            log.info("wechat platform certificates refreshed, count={}, cachePath={}", certificates.size(), properties.getPlatformCertificateCachePath());
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "下载微信支付平台证书失败: " + ex.getMessage());
        }
    }

    public PublicKey resolvePublicKey(String serialNo) throws Exception {
        if (properties.getPlatformPublicKey() != null && !properties.getPlatformPublicKey().isBlank()) {
            return parsePemToPublicKey(properties.getPlatformPublicKey());
        }
        if (properties.getPlatformPublicKeyPath() != null && !properties.getPlatformPublicKeyPath().isBlank()) {
            return parsePemToPublicKey(Files.readString(Path.of(properties.getPlatformPublicKeyPath()), StandardCharsets.UTF_8));
        }
        if (!canAutoDownload()) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "缺少微信支付平台公钥，无法验签真实回调");
        }
        List<CachedPlatformCertificate> certificates = readCache();
        CachedPlatformCertificate matched = pickCertificate(certificates, serialNo);
        if (matched == null) {
            refreshAndPersist();
            certificates = readCache();
            matched = pickCertificate(certificates, serialNo);
        }
        if (matched == null) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "未找到匹配当前回调序列号的微信支付平台证书");
        }
        return parsePemToPublicKey(matched.publicKeyPem());
    }

    private List<CachedPlatformCertificate> downloadPlatformCertificates() throws Exception {
        JsonNode response = sendJson("GET", "/v3/certificates", "");
        List<CachedPlatformCertificate> certificates = new ArrayList<>();
        for (JsonNode item : response.path("data")) {
            String serialNo = item.path("serial_no").asText("");
            if (serialNo.isBlank()) {
                continue;
            }
            String certificatePem = decryptCertificate(item.path("encrypt_certificate"));
            X509Certificate certificate = parseCertificate(certificatePem);
            certificates.add(new CachedPlatformCertificate(
                    serialNo,
                    item.path("effective_time").asText(""),
                    item.path("expire_time").asText(""),
                    toPublicKeyPem(certificate.getPublicKey()),
                    certificatePem
            ));
        }
        if (certificates.isEmpty()) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "微信支付平台证书下载成功，但未返回可用证书");
        }
        certificates.sort(Comparator.comparing(CachedPlatformCertificate::effectiveTime).reversed());
        return certificates;
    }

    private JsonNode sendJson(String method, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_BASE + path))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("Authorization", buildAuthorization(method, path, body))
                .method(method, requestBody(method, body))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw parseWechatError(response.body(), response.statusCode());
        }
        return objectMapper.readTree(response.body());
    }

    private HttpRequest.BodyPublisher requestBody(String method, String body) {
        if ("GET".equalsIgnoreCase(method)) {
            return HttpRequest.BodyPublishers.noBody();
        }
        return HttpRequest.BodyPublishers.ofString(body == null ? "" : body, StandardCharsets.UTF_8);
    }

    private String buildAuthorization(String method, String path, String body) throws Exception {
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String nonceStr = UUID.randomUUID().toString().replace("-", "");
        String normalizedBody = body == null ? "" : body;
        String message = method + "\n" + path + "\n" + timestamp + "\n" + nonceStr + "\n" + normalizedBody + "\n";
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(merchantPrivateKey());
        signer.update(message.getBytes(StandardCharsets.UTF_8));
        String signature = Base64.getEncoder().encodeToString(signer.sign());
        return "WECHATPAY2-SHA256-RSA2048 "
                + "mchid=\"" + properties.getMchId() + "\","
                + "nonce_str=\"" + nonceStr + "\","
                + "timestamp=\"" + timestamp + "\","
                + "serial_no=\"" + properties.getMerchantSerialNumber() + "\","
                + "signature=\"" + signature + "\"";
    }

    private PrivateKey merchantPrivateKey() throws Exception {
        PrivateKey local = cachedPrivateKey;
        if (local != null) {
            return local;
        }
        synchronized (this) {
            if (cachedPrivateKey != null) {
                return cachedPrivateKey;
            }
            String pem = properties.getPrivateKey();
            if ((pem == null || pem.isBlank()) && properties.getPrivateKeyPath() != null && !properties.getPrivateKeyPath().isBlank()) {
                pem = Files.readString(Path.of(properties.getPrivateKeyPath()), StandardCharsets.UTF_8);
            }
            if (pem == null || pem.isBlank()) {
                throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "缺少微信商户私钥");
            }
            String normalized = pem
                    .replace("-----BEGIN PRIVATE " + "KEY-----", "")
                    .replace("-----END PRIVATE " + "KEY-----", "")
                    .replaceAll("\\s", "");
            cachedPrivateKey = KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(normalized)));
            return cachedPrivateKey;
        }
    }

    private String decryptCertificate(JsonNode encryptCertificate) throws Exception {
        if (!properties.hasApiV3Key()) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "缺少微信支付 APIv3 Key，无法解密平台证书");
        }
        byte[] key = properties.getApiV3Key().getBytes(StandardCharsets.UTF_8);
        if (key.length != 32) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "微信支付 APIv3 Key 必须为 32 字节");
        }
        byte[] nonce = encryptCertificate.path("nonce").asText("").getBytes(StandardCharsets.UTF_8);
        byte[] associatedData = encryptCertificate.path("associated_data").asText("").getBytes(StandardCharsets.UTF_8);
        byte[] cipherBytes = Base64.getDecoder().decode(encryptCertificate.path("ciphertext").asText(""));
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        if (associatedData.length > 0) {
            cipher.updateAAD(associatedData);
        }
        return new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8);
    }

    private X509Certificate parseCertificate(String certificatePem) throws Exception {
        CertificateFactory factory = CertificateFactory.getInstance("X.509");
        return (X509Certificate) factory.generateCertificate(new ByteArrayInputStream(certificatePem.getBytes(StandardCharsets.UTF_8)));
    }

    private PublicKey parsePemToPublicKey(String pem) throws Exception {
        if (pem.contains("BEGIN CERTIFICATE")) {
            return parseCertificate(pem).getPublicKey();
        }
        String normalized = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s", "");
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(normalized)));
    }

    private String toPublicKeyPem(PublicKey publicKey) {
        String encoded = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8)).encodeToString(publicKey.getEncoded());
        return "-----BEGIN PUBLIC KEY-----\n" + encoded + "\n-----END PUBLIC KEY-----\n";
    }

    private void writeCache(List<CachedPlatformCertificate> certificates) throws Exception {
        Path path = Path.of(properties.getPlatformCertificateCachePath());
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Files.writeString(path, objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(certificates), StandardCharsets.UTF_8);
    }

    private List<CachedPlatformCertificate> readCache() throws Exception {
        Path path = Path.of(properties.getPlatformCertificateCachePath());
        if (!Files.exists(path)) {
            return List.of();
        }
        String json = Files.readString(path, StandardCharsets.UTF_8);
        if (json.isBlank()) {
            return List.of();
        }
        return objectMapper.readValue(json, new TypeReference<List<CachedPlatformCertificate>>() {
        });
    }

    private CachedPlatformCertificate pickCertificate(List<CachedPlatformCertificate> certificates, String serialNo) {
        if (certificates == null || certificates.isEmpty()) {
            return null;
        }
        if (serialNo != null && !serialNo.isBlank()) {
            for (CachedPlatformCertificate certificate : certificates) {
                if (serialNo.equalsIgnoreCase(certificate.serialNo())) {
                    return certificate;
                }
            }
        }
        return certificates.stream()
                .max(Comparator.comparing(CachedPlatformCertificate::effectiveTime))
                .orElse(null);
    }

    private AppException parseWechatError(String body, int statusCode) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode detail = root.path("detail");
            String message = detail.isTextual() ? detail.asText() : root.path("message").asText("");
            if (!message.isBlank()) {
                return AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "微信平台证书接口调用失败: " + message);
            }
        } catch (Exception ignored) {
        }
        return AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "微信平台证书接口调用失败，HTTP " + statusCode);
    }

    public record CachedPlatformCertificate(
            String serialNo,
            String effectiveTime,
            String expireTime,
            String publicKeyPem,
            String certificatePem
    ) {
    }
}

