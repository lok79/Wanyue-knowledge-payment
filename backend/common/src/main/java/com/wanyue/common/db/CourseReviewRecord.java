package com.wanyue.common.db;

import java.time.LocalDateTime;

public record CourseReviewRecord(
        long id,
        long userId,
        long courseId,
        long orderId,
        int rating,
        String tags,
        String content,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
