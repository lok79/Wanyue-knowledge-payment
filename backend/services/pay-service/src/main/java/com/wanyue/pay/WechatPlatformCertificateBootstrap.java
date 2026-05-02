package com.wanyue.pay;

import com.wanyue.common.service.WechatPlatformCertificateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class WechatPlatformCertificateBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(WechatPlatformCertificateBootstrap.class);

    private final WechatPlatformCertificateService certificateService;

    public WechatPlatformCertificateBootstrap(WechatPlatformCertificateService certificateService) {
        this.certificateService = certificateService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!certificateService.canAutoDownload()) {
            log.info("wechat platform certificate auto-download disabled");
            return;
        }
        try {
            certificateService.refreshAndPersist();
        } catch (Exception ex) {
            log.warn("wechat platform certificate refresh failed on startup: {}", ex.getMessage());
        }
    }
}
