package com.wanyue.auth.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "wanyue.wechat")
public class WechatLoginProperties {
    private boolean mockEnabled = true;
    private String appId = "";
    private String appSecret = "";
    private String h5CallbackUrl = "http://localhost:8080/api/auth/v1/wechat/h5/callback";

    public boolean isMockEnabled() {
        return mockEnabled;
    }

    public void setMockEnabled(boolean mockEnabled) {
        this.mockEnabled = mockEnabled;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getAppSecret() {
        return appSecret;
    }

    public void setAppSecret(String appSecret) {
        this.appSecret = appSecret;
    }

    public String getH5CallbackUrl() {
        return h5CallbackUrl;
    }

    public void setH5CallbackUrl(String h5CallbackUrl) {
        this.h5CallbackUrl = h5CallbackUrl;
    }
}
