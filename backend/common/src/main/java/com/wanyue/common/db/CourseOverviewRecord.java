package com.wanyue.common.db;

import java.time.LocalDateTime;

public record CourseOverviewRecord(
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
        LocalDateTime publishAt,
        String auditRemark,
        int offShelfStatus,
        String offShelfReason,
        String offShelfAuditRemark,
        LocalDateTime offShelfApplyAt,
        boolean hot,
        long buyCount,
        double avgRating,
        int reviewCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String teacherName,
        String categoryName,
        int lessonCount
) {
}
