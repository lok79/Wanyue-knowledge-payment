package com.wanyue.common.db;

import java.time.LocalDateTime;

public record AdminCourseReviewRecord(
        long id,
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
        int saleStatus,
        int currentVersionNo,
        String auditRemark,
        int offShelfStatus,
        String offShelfReason,
        String offShelfAuditRemark,
        LocalDateTime offShelfApplyAt,
        boolean hot,
        LocalDateTime updatedAt,
        String teacherName,
        String categoryName,
        int lessonCount,
        String auditAction,
        LocalDateTime auditedAt
) {
}
