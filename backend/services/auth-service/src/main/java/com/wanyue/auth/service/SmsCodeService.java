package com.wanyue.auth.service;

import com.wanyue.auth.entity.SmsSendLogEntity;
import com.wanyue.auth.entity.SmsVerificationCodeEntity;
import com.wanyue.auth.mapper.SmsSendLogMapper;
import com.wanyue.auth.mapper.SmsVerificationCodeMapper;
import com.wanyue.auth.service.sms.AliyunSmsAuthSender;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.dto.AuthDtos.SmsSendResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
public class SmsCodeService {
    private static final Logger log = LoggerFactory.getLogger(SmsCodeService.class);
    private static final String ALIYUN_AUTH_PREFIX = "ALIYUN_SMS_AUTH:";
    private final SmsCodeProperties properties;
    private final SmsVerificationCodeMapper codeMapper;
    private final SmsSendLogMapper sendLogMapper;
    private final AliyunSmsAuthSender aliyunSmsAuthSender;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    public SmsCodeService(
            SmsCodeProperties properties,
            SmsVerificationCodeMapper codeMapper,
            SmsSendLogMapper sendLogMapper,
            AliyunSmsAuthSender aliyunSmsAuthSender,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.codeMapper = codeMapper;
        this.sendLogMapper = sendLogMapper;
        this.aliyunSmsAuthSender = aliyunSmsAuthSender;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public SmsSendResponse send(String mobile, String bizType) {
        String normalizedBizType = normalizeBizType(bizType);
        LocalDateTime now = LocalDateTime.now();
        SmsVerificationCodeEntity latest = codeMapper.selectLatest(mobile, normalizedBizType);
        if (latest != null && latest.getCooldownUntil() != null && latest.getCooldownUntil().isAfter(now)) {
            throw AppException.badRequest(ErrorCodes.CAPTCHA_TOO_FREQUENT, "验证码发送过于频繁，请稍后再试");
        }

        String provider = normalizeProvider(properties.getProvider());
        try {
            String devCode;
            if ("aliyun-auth".equals(provider)) {
                String outId = normalizedBizType + "-" + UUID.randomUUID();
                AliyunSmsAuthSender.SendResult result = aliyunSmsAuthSender.send(mobile, outId);
                saveProviderCode(mobile, normalizedBizType, result.outId(), now);
                devCode = properties.isDebugReturnCode() ? result.verifyCode() : null;
            } else {
                String code = String.format("%06d", secureRandom.nextInt(1_000_000));
                log.info("M01 console sms code: mobile={}, bizType={}, code={}", maskMobile(mobile), normalizedBizType, code);
                saveLocalCode(mobile, normalizedBizType, code, now);
                devCode = properties.isDebugReturnCode() ? code : null;
            }
            saveLog(mobile, normalizedBizType, provider, "SUCCESS", null, null);
            return new SmsSendResponse(true, properties.getExpireSeconds(), properties.getCooldownSeconds(), devCode);
        } catch (AppException ex) {
            saveLog(mobile, normalizedBizType, provider, "FAILED", ex.code(), ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            saveLog(mobile, normalizedBizType, provider, "FAILED", ErrorCodes.SYSTEM_ERROR, ex.getMessage());
            throw AppException.badRequest(ErrorCodes.CAPTCHA_INVALID, "验证码发送失败");
        }
    }

    public void verify(String mobile, String code) {
        verify(mobile, code, "login");
    }

    @Transactional
    public void verify(String mobile, String code, String bizType) {
        String normalizedBizType = normalizeBizType(bizType);
        SmsVerificationCodeEntity latest = codeMapper.selectLatest(mobile, normalizedBizType);
        LocalDateTime now = LocalDateTime.now();
        if (latest == null || latest.getUsedAt() != null || latest.getExpiresAt().isBefore(now)
                || !verifyCodeByProvider(latest, code)) {
            throw AppException.badRequest(ErrorCodes.CAPTCHA_INVALID, "验证码错误或已过期");
        }
        latest.setUsedAt(now);
        codeMapper.updateById(latest);
    }

    private boolean verifyCodeByProvider(SmsVerificationCodeEntity latest, String code) {
        if (latest.getCodeHash() != null && latest.getCodeHash().startsWith(ALIYUN_AUTH_PREFIX)) {
            String outId = latest.getCodeHash().substring(ALIYUN_AUTH_PREFIX.length());
            return aliyunSmsAuthSender.check(latest.getMobile(), code, outId);
        }
        return passwordEncoder.matches(code, latest.getCodeHash());
    }

    private void saveLocalCode(String mobile, String bizType, String code, LocalDateTime now) {
        SmsVerificationCodeEntity entity = new SmsVerificationCodeEntity();
        entity.setMobile(mobile);
        entity.setBizType(bizType);
        entity.setCodeHash(passwordEncoder.encode(code));
        entity.setExpiresAt(now.plusSeconds(properties.getExpireSeconds()));
        entity.setCooldownUntil(now.plusSeconds(properties.getCooldownSeconds()));
        entity.setCreatedAt(now);
        codeMapper.insert(entity);
    }

    private void saveProviderCode(String mobile, String bizType, String outId, LocalDateTime now) {
        SmsVerificationCodeEntity entity = new SmsVerificationCodeEntity();
        entity.setMobile(mobile);
        entity.setBizType(bizType);
        entity.setCodeHash(ALIYUN_AUTH_PREFIX + outId);
        entity.setExpiresAt(now.plusSeconds(properties.getExpireSeconds()));
        entity.setCooldownUntil(now.plusSeconds(properties.getCooldownSeconds()));
        entity.setCreatedAt(now);
        codeMapper.insert(entity);
    }

    private void saveLog(String mobile, String bizType, String provider, String status, String errorCode, String errorMessage) {
        SmsSendLogEntity entity = new SmsSendLogEntity();
        entity.setMobileMasked(maskMobile(mobile));
        entity.setBizType(bizType);
        entity.setProvider(provider);
        entity.setStatus(status);
        entity.setErrorCode(errorCode);
        entity.setErrorMessage(errorMessage == null ? null : errorMessage.substring(0, Math.min(255, errorMessage.length())));
        entity.setCreatedAt(LocalDateTime.now());
        sendLogMapper.insert(entity);
    }

    private String normalizeBizType(String bizType) {
        return (bizType == null || bizType.isBlank()) ? "login" : bizType.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeProvider(String provider) {
        return "aliyun-auth".equalsIgnoreCase(provider) ? "aliyun-auth" : "console";
    }

    private String maskMobile(String mobile) {
        if (mobile == null || mobile.length() < 7) {
            return "****";
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }
}
