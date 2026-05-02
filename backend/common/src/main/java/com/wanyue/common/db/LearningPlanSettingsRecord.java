package com.wanyue.common.db;

import java.time.LocalDateTime;

public record LearningPlanSettingsRecord(
        long id,
        long userId,
        int weeklyTargetMinutes,
        boolean reminderEnabled,
        String reminderTime,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
