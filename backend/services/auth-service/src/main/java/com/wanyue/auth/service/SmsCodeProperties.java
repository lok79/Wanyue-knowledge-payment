package com.wanyue.auth.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "wanyue.sms")
public class SmsCodeProperties {
    private String provider = "aliyun-auth";
    private boolean debugReturnCode = false;
    private int expireSeconds = 300;
    private int cooldownSeconds = 60;
    private AliyunAuth aliyunAuth = new AliyunAuth();

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public boolean isDebugReturnCode() {
        return debugReturnCode;
    }

    public void setDebugReturnCode(boolean debugReturnCode) {
        this.debugReturnCode = debugReturnCode;
    }

    public int getExpireSeconds() {
        return expireSeconds;
    }

    public void setExpireSeconds(int expireSeconds) {
        this.expireSeconds = expireSeconds;
    }

    public int getCooldownSeconds() {
        return cooldownSeconds;
    }

    public void setCooldownSeconds(int cooldownSeconds) {
        this.cooldownSeconds = cooldownSeconds;
    }

    public AliyunAuth getAliyunAuth() {
        return aliyunAuth;
    }

    public void setAliyunAuth(AliyunAuth aliyunAuth) {
        this.aliyunAuth = aliyunAuth;
    }

    public static class AliyunAuth {
        private String accessKeyId = "";
        private String accessKeySecret = "";
        private String endpoint = "dypnsapi.aliyuncs.com";
        private String schemeName = "";
        private String signName = "";
        private String templateCode = "";
        private String countryCode = "86";

        public String getAccessKeyId() {
            return accessKeyId;
        }

        public void setAccessKeyId(String accessKeyId) {
            this.accessKeyId = accessKeyId;
        }

        public String getAccessKeySecret() {
            return accessKeySecret;
        }

        public void setAccessKeySecret(String accessKeySecret) {
            this.accessKeySecret = accessKeySecret;
        }

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getSchemeName() {
            return schemeName;
        }

        public void setSchemeName(String schemeName) {
            this.schemeName = schemeName;
        }

        public String getSignName() {
            return signName;
        }

        public void setSignName(String signName) {
            this.signName = signName;
        }

        public String getTemplateCode() {
            return templateCode;
        }

        public void setTemplateCode(String templateCode) {
            this.templateCode = templateCode;
        }

        public String getCountryCode() {
            return countryCode;
        }

        public void setCountryCode(String countryCode) {
            this.countryCode = countryCode;
        }
    }
}
