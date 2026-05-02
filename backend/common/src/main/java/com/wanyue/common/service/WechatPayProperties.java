package com.wanyue.common.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wanyue.wechat-pay")
public class WechatPayProperties {
    private String appId = "";
    private String mchId = "";
    private String merchantSerialNumber = "";
    private String privateKey = "";
    private String privateKeyPath = "";
    private String apiV3Key = "";
    private String notifyUrl = "";
    private String refundNotifyUrl = "";
    private String platformPublicKey = "";
    private String platformPublicKeyPath = "";
    private String platformCertificateCachePath = "";
    private boolean autoDownloadPlatformCertificates = false;
    private boolean localAutoSuccess = true;

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getMchId() {
        return mchId;
    }

    public void setMchId(String mchId) {
        this.mchId = mchId;
    }

    public String getApiV3Key() {
        return apiV3Key;
    }

    public void setApiV3Key(String apiV3Key) {
        this.apiV3Key = apiV3Key;
    }

    public String getMerchantSerialNumber() {
        return merchantSerialNumber;
    }

    public void setMerchantSerialNumber(String merchantSerialNumber) {
        this.merchantSerialNumber = merchantSerialNumber;
    }

    public String getPrivateKey() {
        return privateKey;
    }

    public void setPrivateKey(String privateKey) {
        this.privateKey = privateKey;
    }

    public String getPrivateKeyPath() {
        return privateKeyPath;
    }

    public void setPrivateKeyPath(String privateKeyPath) {
        this.privateKeyPath = privateKeyPath;
    }

    public String getNotifyUrl() {
        return notifyUrl;
    }

    public void setNotifyUrl(String notifyUrl) {
        this.notifyUrl = notifyUrl;
    }

    public String getRefundNotifyUrl() {
        return refundNotifyUrl;
    }

    public void setRefundNotifyUrl(String refundNotifyUrl) {
        this.refundNotifyUrl = refundNotifyUrl;
    }

    public String getPlatformPublicKey() {
        return platformPublicKey;
    }

    public void setPlatformPublicKey(String platformPublicKey) {
        this.platformPublicKey = platformPublicKey;
    }

    public String getPlatformPublicKeyPath() {
        return platformPublicKeyPath;
    }

    public void setPlatformPublicKeyPath(String platformPublicKeyPath) {
        this.platformPublicKeyPath = platformPublicKeyPath;
    }

    public String getPlatformCertificateCachePath() {
        return platformCertificateCachePath;
    }

    public void setPlatformCertificateCachePath(String platformCertificateCachePath) {
        this.platformCertificateCachePath = platformCertificateCachePath;
    }

    public boolean isAutoDownloadPlatformCertificates() {
        return autoDownloadPlatformCertificates;
    }

    public void setAutoDownloadPlatformCertificates(boolean autoDownloadPlatformCertificates) {
        this.autoDownloadPlatformCertificates = autoDownloadPlatformCertificates;
    }

    public boolean isLocalAutoSuccess() {
        return localAutoSuccess;
    }

    public void setLocalAutoSuccess(boolean localAutoSuccess) {
        this.localAutoSuccess = localAutoSuccess;
    }

    public boolean hasApiV3Key() {
        return apiV3Key != null && !apiV3Key.isBlank();
    }

    public boolean hasPlatformPublicKey() {
        return (platformPublicKey != null && !platformPublicKey.isBlank())
                || (platformPublicKeyPath != null && !platformPublicKeyPath.isBlank());
    }

    public boolean hasPrivateKey() {
        return (privateKey != null && !privateKey.isBlank()) || (privateKeyPath != null && !privateKeyPath.isBlank());
    }

    public boolean configured() {
        return appId != null && !appId.isBlank()
                && mchId != null && !mchId.isBlank()
                && merchantSerialNumber != null && !merchantSerialNumber.isBlank()
                && hasPrivateKey()
                && hasApiV3Key();
    }

    public boolean queryOnlyMode() {
        return !isLocalAutoSuccess() && !hasPlatformPublicKey() && !isAutoDownloadPlatformCertificates();
    }
}
