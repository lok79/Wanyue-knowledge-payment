package com.wanyue.common.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wanyue.alipay")
public class AlipayProperties {
    private String mode = "sandbox";
    private Config sandbox = new Config();
    private Config production = new Config();

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public Config getSandbox() {
        return sandbox;
    }

    public void setSandbox(Config sandbox) {
        this.sandbox = sandbox == null ? new Config() : sandbox;
    }

    public Config getProduction() {
        return production;
    }

    public void setProduction(Config production) {
        this.production = production == null ? new Config() : production;
    }

    public String getAppId() {
        return active().getAppId();
    }

    public String getGatewayUrl() {
        return active().getGatewayUrl();
    }

    public String getPrivateKey() {
        return active().getPrivateKey();
    }

    public String getAlipayPublicKey() {
        return active().getAlipayPublicKey();
    }

    public String getNotifyUrl() {
        return active().getNotifyUrl();
    }

    public String getReturnUrl() {
        return active().getReturnUrl();
    }

    public boolean configured() {
        Config active = active();
        return notBlank(active.getAppId()) && notBlank(active.getPrivateKey()) && notBlank(active.getAlipayPublicKey());
    }

    public boolean productionMode() {
        return "production".equalsIgnoreCase(mode) || "prod".equalsIgnoreCase(mode);
    }

    private Config active() {
        return productionMode() ? production : sandbox;
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    public static class Config {
        private String appId = "";
        private String gatewayUrl = "";
        private String privateKey = "";
        private String alipayPublicKey = "";
        private String notifyUrl = "";
        private String returnUrl = "";

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getGatewayUrl() {
            return gatewayUrl;
        }

        public void setGatewayUrl(String gatewayUrl) {
            this.gatewayUrl = gatewayUrl;
        }

        public String getPrivateKey() {
            return privateKey;
        }

        public void setPrivateKey(String privateKey) {
            this.privateKey = privateKey;
        }

        public String getAlipayPublicKey() {
            return alipayPublicKey;
        }

        public void setAlipayPublicKey(String alipayPublicKey) {
            this.alipayPublicKey = alipayPublicKey;
        }

        public String getNotifyUrl() {
            return notifyUrl;
        }

        public void setNotifyUrl(String notifyUrl) {
            this.notifyUrl = notifyUrl;
        }

        public String getReturnUrl() {
            return returnUrl;
        }

        public void setReturnUrl(String returnUrl) {
            this.returnUrl = returnUrl;
        }
    }
}
