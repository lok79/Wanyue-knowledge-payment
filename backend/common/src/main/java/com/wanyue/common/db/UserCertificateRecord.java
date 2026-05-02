package com.wanyue.common.db;

import java.time.LocalDateTime;

public record UserCertificateRecord(
        long id,
        long userId,
        long courseId,
        String certificateNo,
        LocalDateTime completedAt,
        LocalDateTime createdAt
) {
}
