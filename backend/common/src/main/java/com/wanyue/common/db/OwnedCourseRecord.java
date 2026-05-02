package com.wanyue.common.db;

import java.time.LocalDateTime;

public record OwnedCourseRecord(
        long courseId,
        String title,
        String coverUrl,
        String courseType,
        String contentForm,
        String teacherName,
        int lessonCount,
        long orderId,
        LocalDateTime boughtAt
) {
}
