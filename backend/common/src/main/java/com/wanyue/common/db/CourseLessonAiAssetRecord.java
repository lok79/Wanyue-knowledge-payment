package com.wanyue.common.db;

import java.time.LocalDateTime;

public record CourseLessonAiAssetRecord(
        long id,
        long lessonId,
        String transcriptStatus,
        String transcriptProvider,
        String sourceMediaUrl,
        String transcriptTaskId,
        String transcriptJsonUrl,
        String subtitleSrtUrl,
        String subtitleVttUrl,
        String aiSummary,
        String summaryModel,
        LocalDateTime transcriptGeneratedAt,
        LocalDateTime summaryGeneratedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
