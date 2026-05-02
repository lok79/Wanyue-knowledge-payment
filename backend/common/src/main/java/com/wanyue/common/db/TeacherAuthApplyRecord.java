package com.wanyue.common.db;

import java.time.LocalDateTime;

public record TeacherAuthApplyRecord(
        long id,
        long userId,
        String realName,
        String intro,
        String certFiles,
        int status,
        String auditRemark,
        Long auditedBy,
        LocalDateTime auditedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
