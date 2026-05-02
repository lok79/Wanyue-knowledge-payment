package com.wanyue.common.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class TeacherHubDtos {
    private TeacherHubDtos() {
    }

    public record TeacherCard(
            long teacherId,
            String displayName,
            String avatarUrl,
            String intro,
            List<String> tags,
            boolean following,
            long followerCount,
            long courseCount,
            long studentCount,
            long livingLiveCount,
            long upcomingLiveCount,
            String headline
    ) {
    }

    public record TeacherLiveCalendarItem(
            long roomId,
            Long courseId,
            long teacherId,
            String title,
            String coverUrl,
            String summary,
            String accessType,
            String courseTitle,
            LocalDateTime startTime,
            LocalDateTime endTime,
            int liveStatus,
            long reservationCount,
            boolean reserved,
            boolean canReserve,
            boolean canEnter
    ) {
    }

    public record TeacherDynamicItem(
            String id,
            String dynamicType,
            long teacherId,
            String teacherName,
            String teacherAvatarUrl,
            String title,
            String summary,
            String chip,
            Long courseId,
            Long roomId,
            String coverUrl,
            LocalDateTime happenedAt
    ) {
    }

    public record TeacherShowcaseResponse(
            TeacherCard teacher,
            List<CourseDtos.CourseCard> courses,
            List<TeacherLiveCalendarItem> liveCalendar,
            List<TeacherDynamicItem> dynamics
    ) {
    }

    public record TeacherDiscoveryResponse(
            List<TeacherCard> recommendedTeachers,
            List<TeacherDynamicItem> followingFeed
    ) {
    }
}
