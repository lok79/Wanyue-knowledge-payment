package com.wanyue.common.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class WechatPayClient {
    private static final String API_BASE = "https://api.mch.weixin.qq.com";

    private final WechatPayProperties properties;
    private final ObjectMapper objectMapper;
    private final WechatPlatformCertificateService platformCertificateService;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private volatile PrivateKey cachedPrivateKey;

    public WechatPayClient(
            WechatPayProperties properties,
            ObjectMapper objectMapper,
            WechatPlatformCertificateService platformCertificateService
    ) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.platformCertificateService = platformCertificateService;
    }

    public Map<String, String> buildPrepayParams(String payNo, int amountCent) {
        return buildPayParams("mock_" + payNo, payNo, amountCent);
    }

    public Map<String, String> createJsapiPrepay(String payNo, String orderNo, String description, int amountCent, String openId) {
        ensureConfigured();
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("appid", properties.getAppId());
            payload.put("mchid", properties.getMchId());
            payload.put("description", description);
            payload.put("out_trade_no", payNo);
            payload.put("notify_url", properties.getNotifyUrl());
            payload.put("attach", orderNo);
            payload.put("amount", Map.of("total", amountCent, "currency", "CNY"));
            payload.put("payer", Map.of("openid", openId));
            JsonNode body = sendJson("POST", "/v3/pay/transactions/jsapi", objectMapper.writeValueAsString(payload));
            String prepayId = body.path("prepay_id").asText("");
            if (prepayId.isBlank()) {
                throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "微信下单失败: 未返回 prepay_id");
            }
            return buildPayParams(prepayId, payNo, amountCent);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "微信下单失败: " + ex.getMessage());
        }
    }

    public WechatTradeQueryResult queryTrade(String payNo) {
        ensureConfigured();
        try {
            String path = "/v3/pay/transactions/out-trade-no/" + encodePath(payNo) + "?mchid=" + encodeQuery(properties.getMchId());
            JsonNode body = sendJson("GET", path, "");
            JsonNode amount = body.path("amount");
            return new WechatTradeQueryResult(
                    body.path("out_trade_no").asText(payNo),
                    body.path("transaction_id").asText(""),
                    body.path("trade_state").asText(""),
                    amount.path("payer_total").asInt(amount.path("total").asInt(0)),
                    body.toString()
            );
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "微信查单失败: " + ex.getMessage());
        }
    }

    public WechatRefundResult refundTrade(String payNo, String refundNo, int refundAmountCent, int totalAmountCent, String reason) {
        ensureConfigured();
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("out_trade_no", payNo);
            payload.put("out_refund_no", refundNo);
            payload.put("amount", Map.of(
                    "refund", refundAmountCent,
                    "total", totalAmountCent,
                    "currency", "CNY"
            ));
            if (reason != null && !reason.isBlank()) {
                payload.put("reason", reason);
            }
            if (properties.getRefundNotifyUrl() != null && !properties.getRefundNotifyUrl().isBlank()) {
                payload.put("notify_url", properties.getRefundNotifyUrl());
            }
            JsonNode body = sendJson("POST", "/v3/refund/domestic/refunds", objectMapper.writeValueAsString(payload));
            return new WechatRefundResult(
                    body.path("out_trade_no").asText(payNo),
                    body.path("out_refund_no").asText(refundNo),
                    body.path("refund_id").asText(""),
                    body.path("status").asText(""),
                    body.toString()
            );
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_REFUND_FAILED, "微信退款失败: " + ex.getMessage());
        }
    }

    public WechatRefundQueryResult queryRefund(String refundNo) {
        ensureConfigured();
        try {
            String path = "/v3/refund/domestic/refunds/" + encodePath(refundNo);
            JsonNode body = sendJson("GET", path, "");
            JsonNode amount = body.path("amount");
            return new WechatRefundQueryResult(
                    body.path("out_refund_no").asText(refundNo),
                    body.path("refund_id").asText(""),
                    body.path("status").asText(""),
                    amount.path("refund").asInt(0),
                    body.toString()
            );
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_REFUND_FAILED, "微信退款查询失败: " + ex.getMessage());
        }
    }

    public WechatCallbackPayload parseAndVerifyCallback(HttpHeaders headers, String body) {
        String timestamp = firstHeader(headers, "Wechatpay-Timestamp");
        String nonce = firstHeader(headers, "Wechatpay-Nonce");
        String signature = firstHeader(headers, "Wechatpay-Signature");
        String serialNo = firstHeader(headers, "Wechatpay-Serial");
        if (timestamp == null || nonce == null || signature == null) {
            throw AppException.badRequest(ErrorCodes.PAY_SIGNATURE_INVALID, "微信回调缺少签名头");
        }
        String message = timestamp + "\n" + nonce + "\n" + body + "\n";
        if (!verifySignature(message, signature, serialNo)) {
            throw AppException.badRequest(ErrorCodes.PAY_SIGNATURE_INVALID, "微信回调签名不合法");
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode payload = decryptResourceIfNeeded(root);
            String payNo = firstText(payload, "payNo", "out_trade_no", "outTradeNo");
            String orderNo = firstText(payload, "orderNo", "attach");
            String transactionId = firstText(payload, "transactionId", "transaction_id");
            String tradeState = firstText(payload, "tradeState", "trade_state", "payStatus", "status");
            int amountCent = amountCent(payload);
            return new WechatCallbackPayload(payNo, orderNo, transactionId, tradeState, amountCent, body);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "微信回调报文解析失败");
        }
    }

    private Map<String, String> buildPayParams(String prepayId, String payNo, int amountCent) {
        try {
            String timeStamp = String.valueOf(Instant.now().getEpochSecond());
            String nonceStr = randomNonce();
            String packageValue = "prepay_id=" + prepayId;
            Map<String, String> params = new LinkedHashMap<>();
            params.put("appId", blankToDefault(properties.getAppId(), "local-wechat-app"));
            params.put("timeStamp", timeStamp);
            params.put("nonceStr", nonceStr);
            params.put("package", packageValue);
            params.put("signType", "RSA");
            params.put("signatureMode", properties.hasPrivateKey() ? "RSA" : "HMAC-SHA256-LOCAL");
            params.put("paySign", signPayMessage(params.get("appId"), timeStamp, nonceStr, packageValue));
            params.put("payNo", payNo);
            params.put("amountCent", String.valueOf(amountCent));
            params.put("notifyUrl", blankToDefault(properties.getNotifyUrl(), "/api/pay/v1/callback/wechat"));
            return params;
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "微信支付参数生成失败");
        }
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
        String nonceStr = randomNonce();
        String normalizedBody = body == null ? "" : body;
        String message = method + "\n" + path + "\n" + timestamp + "\n" + nonceStr + "\n" + normalizedBody + "\n";
        String signature = signWithMerchantKey(message);
        return "WECHATPAY2-SHA256-RSA2048 "
                + "mchid=\"" + properties.getMchId() + "\","
                + "nonce_str=\"" + nonceStr + "\","
                + "timestamp=\"" + timestamp + "\","
                + "serial_no=\"" + properties.getMerchantSerialNumber() + "\","
                + "signature=\"" + signature + "\"";
    }

    private String signPayMessage(String appId, String timeStamp, String nonceStr, String packageValue) throws Exception {
        String message = appId + "\n" + timeStamp + "\n" + nonceStr + "\n" + packageValue + "\n";
        if (!properties.hasPrivateKey()) {
            return signLocal(message);
        }
        return signWithMerchantKey(message);
    }

    private String signWithMerchantKey(String message) throws Exception {
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(merchantPrivateKey());
        signer.update(message.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signer.sign());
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

    private JsonNode decryptResourceIfNeeded(JsonNode root) throws Exception {
        JsonNode resource = root.path("resource");
        if (!resource.hasNonNull("ciphertext")) {
            return root;
        }
        if (!properties.hasApiV3Key()) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "缺少微信支付 APIv3 Key，无法解密回调");
        }
        byte[] key = properties.getApiV3Key().getBytes(StandardCharsets.UTF_8);
        if (key.length != 32) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "微信支付 APIv3 Key 必须为 32 字节");
        }
        byte[] nonce = resource.path("nonce").asText("").getBytes(StandardCharsets.UTF_8);
        byte[] associatedData = resource.path("associated_data").asText("").getBytes(StandardCharsets.UTF_8);
        byte[] cipherBytes = Base64.getDecoder().decode(resource.path("ciphertext").asText(""));
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        if (associatedData.length > 0) {
            cipher.updateAAD(associatedData);
        }
        return objectMapper.readTree(new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8));
    }

    private boolean verifySignature(String message, String signature, String serialNo) {
        if (properties.hasPlatformPublicKey() || platformCertificateService.canAutoDownload()) {
            return verifyRsa(message, signature, serialNo);
        }
        if (!properties.isLocalAutoSuccess()) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "缺少微信支付平台公钥，无法验签真实回调");
        }
        return MessageDigest.isEqual(signLocal(message).getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
    }

    private boolean verifyRsa(String message, String signature, String serialNo) {
        try {
            PublicKey publicKey = platformCertificateService.resolvePublicKey(serialNo);
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(publicKey);
            verifier.update(message.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(signature));
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_SIGNATURE_INVALID, "微信回调 RSA 验签失败");
        }
    }

    private PublicKey parsePublicKey(String pem) throws Exception {
        String normalized = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s", "");
        byte[] decoded = Base64.getDecoder().decode(normalized);
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decoded));
    }

    private String signLocal(String message) {
        try {
            String key = properties.hasApiV3Key() ? properties.getApiV3Key() : "wanyue-local-wechat-pay-dev-key";
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getEncoder().encodeToString(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "微信支付本地签名失败");
        }
    }

    private AppException parseWechatError(String body, int statusCode) {
        try {
            JsonNode root = objectMapper.readTree(body);
            String message = firstText(root, "message", "errmsg", "detail");
            if (message != null && !message.isBlank()) {
                return AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "微信接口调用失败: " + message);
            }
        } catch (Exception ignored) {
        }
        return AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "微信接口调用失败，HTTP " + statusCode);
    }

    private void ensureConfigured() {
        if (!properties.configured()) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "微信支付配置不完整，请配置 AppID、商户号、商户证书序列号、商户私钥和 APIv3 Key");
        }
    }

    private String randomNonce() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private String blankToDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String firstHeader(HttpHeaders headers, String name) {
        String value = headers.getFirst(name);
        return value == null || value.isBlank() ? null : value;
    }

    private String firstText(JsonNode node, String... fields) {
        for (String field : fields) {
            JsonNode value = node.path(field);
            if (!value.isMissingNode() && !value.isNull() && !value.asText("").isBlank()) {
                return value.asText();
            }
        }
        return null;
    }

    private int amountCent(JsonNode node) {
        if (node.has("amountCent")) {
            return node.path("amountCent").asInt(0);
        }
        JsonNode amount = node.path("amount");
        if (amount.has("payer_total")) {
            return amount.path("payer_total").asInt(0);
        }
        if (amount.has("total")) {
            return amount.path("total").asInt(0);
        }
        return 0;
    }

    private String encodePath(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String encodeQuery(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public record WechatCallbackPayload(
            String payNo,
            String orderNo,
            String transactionId,
            String tradeState,
            int amountCent,
            String rawBody
    ) {
        public boolean success() {
            return "SUCCESS".equalsIgnoreCase(tradeState) || "2".equals(tradeState);
        }
    }

    public record WechatTradeQueryResult(
            String outTradeNo,
            String transactionId,
            String tradeState,
            int amountCent,
            String rawBody
    ) {
        public boolean success() {
            return "SUCCESS".equalsIgnoreCase(tradeState);
        }

        public boolean paying() {
            return "USERPAYING".equalsIgnoreCase(tradeState) || "NOTPAY".equalsIgnoreCase(tradeState);
        }

        public boolean terminalFailure() {
            return "CLOSED".equalsIgnoreCase(tradeState)
                    || "REVOKED".equalsIgnoreCase(tradeState)
                    || "PAYERROR".equalsIgnoreCase(tradeState);
        }
    }

    public record WechatRefundResult(
            String outTradeNo,
            String outRefundNo,
            String refundId,
            String status,
            String rawBody
    ) {
        public boolean success() {
            return "SUCCESS".equalsIgnoreCase(status);
        }

        public boolean processing() {
            return "PROCESSING".equalsIgnoreCase(status);
        }
    }

    public record WechatRefundQueryResult(
            String outRefundNo,
            String refundId,
            String status,
            int refundAmountCent,
            String rawBody
    ) {
        public boolean success() {
            return "SUCCESS".equalsIgnoreCase(status);
        }

        public boolean processing() {
            return "PROCESSING".equalsIgnoreCase(status);
        }

        public boolean terminalFailure() {
            return "ABNORMAL".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status);
        }
    }
}

