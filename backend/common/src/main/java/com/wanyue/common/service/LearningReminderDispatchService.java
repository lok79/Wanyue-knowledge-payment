package com.wanyue.common.service;

import com.wanyue.common.db.LearningReminderRepository;
import com.xxl.job.core.context.XxlJobHelper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class LearningReminderDispatchService {
    private static final ZoneId ZONE_ID = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final int BATCH_SIZE = 500;

    private final LearningReminderRepository learningReminderRepository;
    private final UserMessageService userMessageService;

    public LearningReminderDispatchService(
            LearningReminderRepository learningReminderRepository,
            UserMessageService userMessageService
    ) {
        this.learningReminderRepository = learningReminderRepository;
        this.userMessageService = userMessageService;
    }

    public DispatchResult dispatchNow() {
        LocalDate today = LocalDate.now(ZONE_ID);
        String reminderTime = LocalTime.now(ZONE_ID).format(TIME_FORMATTER);
        return dispatchAt(today, reminderTime);
    }

    public DispatchResult dispatchAt(LocalDate date, String reminderTime) {
        long afterUserId = 0L;
        int scanned = 0;
        int sent = 0;
        int skipped = 0;
        int failed = 0;

        while (true) {
            List<Long> userIds = learningReminderRepository.findDueUserIdsAfter(reminderTime, afterUserId, BATCH_SIZE);
            if (userIds.isEmpty()) {
                break;
            }
            for (Long userId : userIds) {
                afterUserId = userId;
                scanned++;
                boolean created = learningReminderRepository.createSendLogIfAbsent(userId, date, reminderTime);
                if (!created) {
                    skipped++;
                    continue;
                }
                try {
                    long messageId = userMessageService.sendSystemMessageWithId(
                            userId,
                            "学习提醒",
                            "现在是你设置的学习提醒时间（" + reminderTime + "），继续完成今天的学习计划吧。"
                    );
                    learningReminderRepository.markSendSuccess(userId, date, reminderTime, messageId);
                    sent++;
                } catch (Exception ex) {
                    learningReminderRepository.markSendFailure(userId, date, reminderTime, trimError(ex.getMessage()));
                    failed++;
                }
            }
        }

        DispatchResult result = new DispatchResult(date, reminderTime, scanned, sent, skipped, failed);
        XxlJobHelper.log("learning reminder dispatch done: date={0}, time={1}, scanned={2}, sent={3}, skipped={4}, failed={5}",
                date, reminderTime, scanned, sent, skipped, failed);
        return result;
    }

    private String trimError(String errorMsg) {
        if (errorMsg == null || errorMsg.isBlank()) {
            return "unknown error";
        }
        return errorMsg.length() <= 500 ? errorMsg : errorMsg.substring(0, 500);
    }

    public record DispatchResult(
            LocalDate date,
            String reminderTime,
            int scanned,
            int sent,
            int skipped,
            int failed
    ) {
    }
}
