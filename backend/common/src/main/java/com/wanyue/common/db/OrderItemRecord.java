package com.wanyue.common.db;

import java.time.LocalDateTime;

public record OrderItemRecord(
        long id,
        long orderId,
        long courseId,
        String courseTitle,
        int priceCent,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
