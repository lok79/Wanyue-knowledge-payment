package com.wanyue.common.db;

import java.time.LocalDateTime;

public record LiveRoomRecord(
        long id,
        Long courseId,
        long teacherId,
        String title,
        String coverUrl,
        String summary,
        String accessType,
        boolean squareVisible,
        LocalDateTime startTime,
        LocalDateTime endTime,
        LocalDateTime actualStartTime,
        LocalDateTime actualEndTime,
        int liveStatus,
        String pushUrl,
        String playUrl,
        String replayUrl,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        long reservationCount,
        String courseTitle,
        String teacherName,
        String teacherAvatar
) {
}
