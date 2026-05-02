package com.wanyue.auth.service.sms;

import com.aliyun.dypnsapi20170525.Client;
import com.aliyun.dypnsapi20170525.models.CheckSmsVerifyCodeRequest;
import com.aliyun.dypnsapi20170525.models.CheckSmsVerifyCodeResponse;
import com.aliyun.dypnsapi20170525.models.CheckSmsVerifyCodeResponseBody;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeRequest;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeResponse;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeResponseBody;
import com.aliyun.teaopenapi.models.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.auth.service.SmsCodeProperties;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class AliyunSmsAuthSender {
    private static final Logger log = LoggerFactory.getLogger(AliyunSmsAuthSender.class);
    private final SmsCodeProperties properties;
    private final ObjectMapper objectMapper;

    public AliyunSmsAuthSender(SmsCodeProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public SendResult send(String mobile, String outId) {
        try {
            SmsCodeProperties.AliyunAuth config = requireConfig();
            long validMinutes = Math.max(1, properties.getExpireSeconds() / 60);
            SendSmsVerifyCodeRequest request = new SendSmsVerifyCodeRequest()
                    .setPhoneNumber(mobile)
                    .setCountryCode(config.getCountryCode())
                    .setOutId(outId)
                    .setSignName(config.getSignName())
                    .setTemplateCode(config.getTemplateCode())
                    .setTemplateParam(objectMapper.writeValueAsString(Map.of("code", "##code##", "min", String.valueOf(validMinutes))))
                    .setCodeLength(6L)
                    .setValidTime((long) properties.getExpireSeconds())
                    .setInterval((long) properties.getCooldownSeconds())
                    .setReturnVerifyCode(properties.isDebugReturnCode());
            if (!isBlank(config.getSchemeName())) {
                request.setSchemeName(config.getSchemeName());
            }

            SendSmsVerifyCodeResponse response = client(config).sendSmsVerifyCode(request);
            SendSmsVerifyCodeResponseBody body = response.getBody();
            if (body == null || !Boolean.TRUE.equals(body.getSuccess()) || !"OK".equals(body.getCode())) {
                throw AppException.badRequest(ErrorCodes.CAPTCHA_INVALID, body == null ? "短信认证发送失败" : body.getMessage());
            }
            String responseOutId = body.getModel() == null ? outId : body.getModel().getOutId();
            String verifyCode = body.getModel() == null ? null : body.getModel().getVerifyCode();
            log.info("Aliyun SMS auth sent: mobile={}, outId={}, requestId={}", maskMobile(mobile), responseOutId, body.getRequestId());
            return new SendResult(responseOutId == null ? outId : responseOutId, verifyCode);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.CAPTCHA_INVALID, "短信认证发送失败：" + ex.getMessage());
        }
    }

    public boolean check(String mobile, String verifyCode, String outId) {
        try {
            SmsCodeProperties.AliyunAuth config = requireConfig();
            CheckSmsVerifyCodeRequest request = new CheckSmsVerifyCodeRequest()
                    .setPhoneNumber(mobile)
                    .setCountryCode(config.getCountryCode())
                    .setVerifyCode(verifyCode)
                    .setOutId(outId)
                    .setCaseAuthPolicy(1L);
            if (!isBlank(config.getSchemeName())) {
                request.setSchemeName(config.getSchemeName());
            }

            CheckSmsVerifyCodeResponse response = client(config).checkSmsVerifyCode(request);
            CheckSmsVerifyCodeResponseBody body = response.getBody();
            String verifyResult = body == null || body.getModel() == null ? null : body.getModel().getVerifyResult();
            log.info("Aliyun SMS auth check: mobile={}, outId={}, code={}, success={}, verifyResult={}",
                    maskMobile(mobile), outId, body == null ? null : body.getCode(), body == null ? null : body.getSuccess(), verifyResult);
            return body != null
                    && Boolean.TRUE.equals(body.getSuccess())
                    && "OK".equals(body.getCode())
                    && body.getModel() != null
                    && "PASS".equals(verifyResult);
        } catch (Exception ex) {
            log.warn("Aliyun SMS auth check failed: mobile={}, outId={}, message={}", maskMobile(mobile), outId, ex.getMessage());
            return false;
        }
    }

    private Client client(SmsCodeProperties.AliyunAuth config) throws Exception {
        Config clientConfig = new Config()
                .setAccessKeyId(config.getAccessKeyId())
                .setAccessKeySecret(config.getAccessKeySecret());
        clientConfig.endpoint = config.getEndpoint();
        return new Client(clientConfig);
    }

    private SmsCodeProperties.AliyunAuth requireConfig() {
        SmsCodeProperties.AliyunAuth config = properties.getAliyunAuth();
        if (isBlank(config.getAccessKeyId()) || isBlank(config.getAccessKeySecret())
                || isBlank(config.getSignName()) || isBlank(config.getTemplateCode())) {
            throw AppException.badRequest(ErrorCodes.CAPTCHA_INVALID, "短信认证服务参数未配置完整");
        }
        return config;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String maskMobile(String mobile) {
        if (mobile == null || mobile.length() < 7) {
            return "****";
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }

    public record SendResult(String outId, String verifyCode) {
    }
}
