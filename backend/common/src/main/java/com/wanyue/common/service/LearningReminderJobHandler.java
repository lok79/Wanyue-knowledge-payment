package com.wanyue.common.service;

import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

@Component
public class LearningReminderJobHandler {
    private static final Logger log = LoggerFactory.getLogger(LearningReminderJobHandler.class);
    private final LearningReminderDispatchService learningReminderDispatchService;

    public LearningReminderJobHandler(LearningReminderDispatchService learningReminderDispatchService) {
        this.learningReminderDispatchService = learningReminderDispatchService;
    }

    @XxlJob("learnReminderDispatchJob")
    public void learnReminderDispatchJob() {
        String param = XxlJobHelper.getJobParam();
        XxlJobHelper.log("learnReminderDispatchJob triggered, param={0}", param == null ? "" : param);
        log.info("XXL learnReminderDispatchJob triggered, param={}", param);
        LearningReminderDispatchService.DispatchResult result = dispatchByParam(param);
        String summary = "done: date=%s, time=%s, scanned=%d, sent=%d, skipped=%d, failed=%d"
                .formatted(result.date(), result.reminderTime(), result.scanned(), result.sent(), result.skipped(), result.failed());
        XxlJobHelper.log(summary);
        if (result.failed() > 0) {
            XxlJobHelper.handleFail(summary);
            return;
        }
        XxlJobHelper.handleSuccess(summary);
    }

    private LearningReminderDispatchService.DispatchResult dispatchByParam(String param) {
        if (param == null || param.isBlank()) {
            return learningReminderDispatchService.dispatchNow();
        }
        String[] parts = param.trim().split("\\s+");
        if (parts.length != 2) {
            return learningReminderDispatchService.dispatchNow();
        }
        try {
            LocalDate date = LocalDate.parse(parts[0]);
            String time = parts[1];
            if (!time.matches("^([01]\\d|2[0-3]):[0-5]\\d$")) {
                return learningReminderDispatchService.dispatchNow();
            }
            return learningReminderDispatchService.dispatchAt(date, time);
        } catch (DateTimeParseException ex) {
            return learningReminderDispatchService.dispatchNow();
        }
    }
}
