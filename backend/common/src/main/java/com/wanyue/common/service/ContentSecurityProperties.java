package com.wanyue.common.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wanyue.content-security")
public class ContentSecurityProperties {
    private boolean ignoreCase = true;
    private boolean normalizeFullWidth = true;
    private boolean skipSeparators = true;

    public boolean isIgnoreCase() {
        return ignoreCase;
    }

    public void setIgnoreCase(boolean ignoreCase) {
        this.ignoreCase = ignoreCase;
    }

    public boolean isNormalizeFullWidth() {
        return normalizeFullWidth;
    }

    public void setNormalizeFullWidth(boolean normalizeFullWidth) {
        this.normalizeFullWidth = normalizeFullWidth;
    }

    public boolean isSkipSeparators() {
        return skipSeparators;
    }

    public void setSkipSeparators(boolean skipSeparators) {
        this.skipSeparators = skipSeparators;
    }
}
