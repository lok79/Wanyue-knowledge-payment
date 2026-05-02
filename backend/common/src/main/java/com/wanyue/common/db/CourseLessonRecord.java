package com.wanyue.common.db;

import java.time.LocalDateTime;

public record CourseLessonRecord(
        long id,
        long courseId,
        String lessonType,
        String title,
        String mediaUrl,
        String vodVideoId,
        String contentHtml,
        String externalPlatform,
        String externalRef,
        String externalUrl,
        int durationSec,
        int sort,
        int status,
        boolean isTrial,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
