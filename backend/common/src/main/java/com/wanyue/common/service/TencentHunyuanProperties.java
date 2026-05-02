package com.wanyue.common.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wanyue.tencent-hunyuan")
public class TencentHunyuanProperties {
    private String secretId = "";
    private String secretKey = "";
    private String token = "";
    private String region = "ap-guangzhou";
    private String action = "TextToImageLite";
    private String version = "2022-12-29";
    private String resolution = "1024:1024";
    private int logoAdd = 0;
    private int requestTimeoutSeconds = 30;

    public String getSecretId() {
        return secretId;
    }

    public void setSecretId(String secretId) {
        this.secretId = secretId;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getResolution() {
        return resolution;
    }

    public void setResolution(String resolution) {
        this.resolution = resolution;
    }

    public int getLogoAdd() {
        return logoAdd;
    }

    public void setLogoAdd(int logoAdd) {
        this.logoAdd = logoAdd;
    }

    public int getRequestTimeoutSeconds() {
        return requestTimeoutSeconds;
    }

    public void setRequestTimeoutSeconds(int requestTimeoutSeconds) {
        this.requestTimeoutSeconds = requestTimeoutSeconds;
    }

    public boolean configured() {
        return notBlank(secretId) && notBlank(secretKey);
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
