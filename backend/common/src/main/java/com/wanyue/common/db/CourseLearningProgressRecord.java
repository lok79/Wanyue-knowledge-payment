package com.wanyue.common.db;

import java.time.LocalDateTime;

public record CourseLearningProgressRecord(
        long id,
        long userId,
        long courseId,
        long lessonId,
        int progressSec,
        int progressPercent,
        int lastPositionSec,
        int watchedSeconds,
        int coveragePercent,
        String watchedRanges,
        LocalDateTime lastLearnAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public int effectiveLastPositionSec() {
        return lastPositionSec > 0 ? lastPositionSec : Math.max(progressSec, 0);
    }

    public int effectiveCoveragePercent() {
        return coveragePercent > 0 ? coveragePercent : Math.max(progressPercent, 0);
    }
}
