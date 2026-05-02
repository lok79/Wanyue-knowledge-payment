package com.wanyue.common.db;

import java.time.LocalDateTime;

public record LearningQueueRecord(
        long id,
        long userId,
        long courseId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
