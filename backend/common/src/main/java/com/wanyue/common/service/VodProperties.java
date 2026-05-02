package com.wanyue.common.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wanyue.vod")
public class VodProperties {
    private String regionId = "cn-shanghai";
    private String accessKeyId = "";
    private String accessKeySecret = "";
    private int playAuthExpireSeconds = 3600;

    public String getRegionId() {
        return regionId;
    }

    public void setRegionId(String regionId) {
        this.regionId = regionId;
    }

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

    public int getPlayAuthExpireSeconds() {
        return playAuthExpireSeconds;
    }

    public void setPlayAuthExpireSeconds(int playAuthExpireSeconds) {
        this.playAuthExpireSeconds = playAuthExpireSeconds;
    }

    public boolean configured() {
        return notBlank(accessKeyId) && notBlank(accessKeySecret);
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
