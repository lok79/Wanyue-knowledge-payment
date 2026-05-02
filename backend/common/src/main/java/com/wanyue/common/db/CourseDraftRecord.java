package com.wanyue.common.db;

import java.time.LocalDateTime;

public record CourseDraftRecord(
        long id,
        long courseId,
        long teacherId,
        long categoryId,
        String title,
        String coverUrl,
        String courseType,
        String contentForm,
        int priceCent,
        String payType,
        boolean trialEnabled,
        int status,
        String auditRemark,
        int sourceVersionNo,
        int targetVersionNo,
        boolean hot,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
