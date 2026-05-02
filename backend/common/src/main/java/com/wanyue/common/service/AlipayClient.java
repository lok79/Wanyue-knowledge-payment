package com.wanyue.common.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;

@Component
public class AlipayClient {
    private static final DateTimeFormatter ALIPAY_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AlipayProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public AlipayClient(AlipayProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public AlipayPayPayload buildWapPay(String payNo, String orderNo, String subject, int amountCent) {
        ensureConfigured();
        try {
            Map<String, String> params = new TreeMap<>();
            params.put("app_id", properties.getAppId());
            params.put("method", "alipay.trade.wap.pay");
            params.put("format", "JSON");
            params.put("charset", "utf-8");
            params.put("sign_type", "RSA2");
            params.put("timestamp", ALIPAY_TIME_FORMATTER.format(LocalDateTime.now()));
            params.put("version", "1.0");
            params.put("notify_url", properties.getNotifyUrl());
            params.put("return_url", appendReturnQuery(properties.getReturnUrl(), orderNo, payNo));
            params.put("biz_content", objectMapper.writeValueAsString(Map.of(
                    "out_trade_no", payNo,
                    "total_amount", amountYuan(amountCent),
                    "subject", subject,
                    "product_code", "QUICK_WAP_WAY",
                    "quit_url", properties.getReturnUrl()
            )));
            params.put("sign", sign(buildRequestSignContent(params)));
            String query = buildEncodedQuery(params);
            String payUrl = properties.getGatewayUrl() + "?" + query;
            String payForm = """
                    <form id="alipay_submit" name="alipay_submit" action="%s" method="post">%s</form>
                    <script>document.forms['alipay_submit'].submit();</script>
                    """.formatted(properties.getGatewayUrl(), buildHiddenInputs(params));
            return new AlipayPayPayload(payUrl, payForm);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "支付宝支付参数生成失败");
        }
    }

    public boolean verifyNotify(Map<String, String> params) {
        ensureConfigured();
        String signature = params.get("sign");
        if (signature == null || signature.isBlank()) {
            return false;
        }
        try {
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(parsePublicKey(properties.getAlipayPublicKey()));
            verifier.update(buildNotifyVerifyContent(params).getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(signature));
        } catch (Exception ex) {
            return false;
        }
    }

    public AlipayQueryResult queryTrade(String payNo) {
        ensureConfigured();
        try {
            Map<String, String> params = new TreeMap<>();
            params.put("app_id", properties.getAppId());
            params.put("method", "alipay.trade.query");
            params.put("format", "JSON");
            params.put("charset", "utf-8");
            params.put("sign_type", "RSA2");
            params.put("timestamp", ALIPAY_TIME_FORMATTER.format(LocalDateTime.now()));
            params.put("version", "1.0");
            params.put("biz_content", objectMapper.writeValueAsString(Map.of("out_trade_no", payNo)));
            params.put("sign", sign(buildRequestSignContent(params)));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getGatewayUrl()))
                    .header("Content-Type", "application/x-www-form-urlencoded;charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(buildEncodedQuery(params), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            JsonNode root = objectMapper.readTree(response.body());
            verifySyncResponse(root, response.body(), "alipay_trade_query_response");
            JsonNode data = root.path("alipay_trade_query_response");
            return new AlipayQueryResult(
                    data.path("code").asText(""),
                    data.path("msg").asText(""),
                    data.path("out_trade_no").asText(payNo),
                    data.path("trade_no").asText(""),
                    data.path("trade_status").asText(""),
                    data.path("total_amount").asText("")
            );
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "支付宝查单失败");
        }
    }

    public AlipayRefundResult refundTrade(String payNo, String refundNo, int refundAmountCent, String reason) {
        ensureConfigured();
        try {
            Map<String, String> params = new TreeMap<>();
            params.put("app_id", properties.getAppId());
            params.put("method", "alipay.trade.refund");
            params.put("format", "JSON");
            params.put("charset", "utf-8");
            params.put("sign_type", "RSA2");
            params.put("timestamp", ALIPAY_TIME_FORMATTER.format(LocalDateTime.now()));
            params.put("version", "1.0");
            Map<String, Object> bizContent = new TreeMap<>();
            bizContent.put("out_trade_no", payNo);
            bizContent.put("refund_amount", amountYuan(refundAmountCent));
            bizContent.put("out_request_no", refundNo);
            if (reason != null && !reason.isBlank()) {
                bizContent.put("refund_reason", reason);
            }
            params.put("biz_content", objectMapper.writeValueAsString(bizContent));
            params.put("sign", sign(buildRequestSignContent(params)));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getGatewayUrl()))
                    .header("Content-Type", "application/x-www-form-urlencoded;charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(buildEncodedQuery(params), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            JsonNode root = objectMapper.readTree(response.body());
            verifySyncResponse(root, response.body(), "alipay_trade_refund_response");
            JsonNode data = root.path("alipay_trade_refund_response");
            return new AlipayRefundResult(
                    data.path("code").asText(""),
                    data.path("msg").asText(""),
                    data.path("out_trade_no").asText(payNo),
                    data.path("trade_no").asText(""),
                    data.path("out_request_no").asText(refundNo),
                    data.path("refund_fee").asText(""),
                    data.path("gmt_refund_pay").asText(""),
                    response.body()
            );
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_REFUND_FAILED, "支付宝退款失败");
        }
    }

    private void ensureConfigured() {
        if (!properties.configured()) {
            throw AppException.badRequest(ErrorCodes.PAY_CONFIG_INVALID, "支付宝沙箱配置不完整，请配置 APP_ID、应用私钥和支付宝公钥");
        }
    }

    private String buildRequestSignContent(Map<String, String> params) {
        return new TreeMap<>(params).entrySet().stream()
                .filter(entry -> !"sign".equals(entry.getKey()))
                .filter(entry -> entry.getValue() != null && !entry.getValue().isBlank())
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .reduce((left, right) -> left + "&" + right)
                .orElse("");
    }

    private String buildNotifyVerifyContent(Map<String, String> params) {
        return new TreeMap<>(params).entrySet().stream()
                .filter(entry -> !"sign".equals(entry.getKey()) && !"sign_type".equals(entry.getKey()))
                .filter(entry -> entry.getValue() != null && !entry.getValue().isBlank())
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .reduce((left, right) -> left + "&" + right)
                .orElse("");
    }

    private String buildEncodedQuery(Map<String, String> params) {
        return params.entrySet().stream()
                .filter(entry -> entry.getValue() != null && !entry.getValue().isBlank())
                .map(entry -> urlEncode(entry.getKey()) + "=" + urlEncode(entry.getValue()))
                .reduce((left, right) -> left + "&" + right)
                .orElse("");
    }

    private String buildHiddenInputs(Map<String, String> params) {
        return params.entrySet().stream()
                .filter(entry -> entry.getValue() != null && !entry.getValue().isBlank())
                .map(entry -> "<input type=\"hidden\" name=\"%s\" value=\"%s\"/>".formatted(escapeHtml(entry.getKey()), escapeHtml(entry.getValue())))
                .reduce("", String::concat);
    }

    private void verifySyncResponse(JsonNode root, String body, String responseField) {
        String signature = root.path("sign").asText("");
        if (signature.isBlank()) {
            return;
        }
        String content = extractResponseContent(body, responseField);
        if (content.isBlank()) {
            throw AppException.badRequest(ErrorCodes.PAY_SIGNATURE_INVALID, "支付宝查单响应验签内容为空");
        }
        try {
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(parsePublicKey(properties.getAlipayPublicKey()));
            verifier.update(content.getBytes(StandardCharsets.UTF_8));
            if (!verifier.verify(Base64.getDecoder().decode(signature))) {
                throw AppException.badRequest(ErrorCodes.PAY_SIGNATURE_INVALID, "支付宝查单响应签名不合法");
            }
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.PAY_SIGNATURE_INVALID, "支付宝查单响应验签失败");
        }
    }

    private String extractResponseContent(String body, String responseField) {
        String marker = "\"" + responseField + "\":";
        int markerIndex = body.indexOf(marker);
        if (markerIndex < 0) {
            return "";
        }
        int start = body.indexOf('{', markerIndex + marker.length());
        if (start < 0) {
            return "";
        }
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = start; i < body.length(); i++) {
            char current = body.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (current == '\\') {
                escaped = true;
                continue;
            }
            if (current == '"') {
                inString = !inString;
                continue;
            }
            if (inString) {
                continue;
            }
            if (current == '{') {
                depth += 1;
            } else if (current == '}') {
                depth -= 1;
                if (depth == 0) {
                    return body.substring(start, i + 1);
                }
            }
        }
        return "";
    }

    private String sign(String content) throws Exception {
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(parsePrivateKey(properties.getPrivateKey()));
        signer.update(content.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signer.sign());
    }

    private PrivateKey parsePrivateKey(String value) throws Exception {
        String normalized = normalizePem(value, "PRIVATE KEY");
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(normalized)));
    }

    private PublicKey parsePublicKey(String value) throws Exception {
        String normalized = normalizePem(value, "PUBLIC KEY");
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(normalized)));
    }

    private String normalizePem(String value, String type) {
        return value
                .replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "")
                .replaceAll("\\s", "");
    }

    private String appendReturnQuery(String baseUrl, String orderNo, String payNo) {
        String separator = baseUrl.contains("?") ? "&" : "?";
        return baseUrl + separator + "orderNo=" + urlEncode(orderNo) + "&payNo=" + urlEncode(payNo);
    }

    private String amountYuan(int amountCent) {
        return BigDecimal.valueOf(amountCent, 2).toPlainString();
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    public record AlipayPayPayload(String payUrl, String payForm) {
    }

    public record AlipayQueryResult(
            String code,
            String msg,
            String outTradeNo,
            String tradeNo,
            String tradeStatus,
            String totalAmount
    ) {
        public boolean success() {
            return "10000".equals(code) && ("TRADE_SUCCESS".equals(tradeStatus) || "TRADE_FINISHED".equals(tradeStatus));
        }

        public boolean terminalFailure() {
            return "TRADE_CLOSED".equals(tradeStatus);
        }
    }

    public record AlipayRefundResult(
            String code,
            String msg,
            String outTradeNo,
            String tradeNo,
            String outRequestNo,
            String refundFee,
            String refundTime,
            String rawBody
    ) {
        public boolean success() {
            return "10000".equals(code);
        }
    }
}
