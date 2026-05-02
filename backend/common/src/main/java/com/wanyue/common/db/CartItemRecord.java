package com.wanyue.common.db;

import java.time.LocalDateTime;

public record CartItemRecord(
        long id,
        long userId,
        long courseId,
        String courseTitle,
        String coverUrl,
        String teacherName,
        int priceCent,
        int courseStatus,
        boolean selected,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
