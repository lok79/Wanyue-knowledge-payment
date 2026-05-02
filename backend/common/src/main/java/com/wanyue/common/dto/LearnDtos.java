package com.wanyue.common.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.time.LocalDateTime;
import java.util.List;

public final class LearnDtos {
    private LearnDtos() {
    }

    public record MyCourseItem(
            long courseId,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            String teacherName,
            int lessonCount,
            int learnedLessonCount,
            int overallProgressPercent,
            double overallProgressPercentDecimal,
            Long continueLessonId,
            String continueLessonTitle,
            LocalDateTime lastLearnAt,
            boolean purchased,
            Long certificateId
    ) {
    }

    public record MyCourseListResponse(
            List<MyCourseItem> list,
            long total
    ) {
    }

    public record LearnLessonProgressItem(
            long id,
            String lessonType,
            String title,
            int durationSec,
            int sort,
            int progressSec,
            int progressPercent,
            double progressPercentDecimal,
            int lastPositionSec,
            int watchedSeconds,
            int requiredCoveragePercent,
            boolean unlocked,
            LocalDateTime lastLearnAt,
            boolean completed
    ) {
    }

    public record LearnCourseLessonsResponse(
            long courseId,
            String courseTitle,
            String coverUrl,
            String teacherName,
            String courseType,
            String contentForm,
            int totalLessonCount,
            int learnedLessonCount,
            int overallProgressPercent,
            double overallProgressPercentDecimal,
            Long recentLessonId,
            List<LearnLessonProgressItem> list
    ) {
    }

    public record LearnLessonDetailResponse(
            long courseId,
            String courseTitle,
            String coverUrl,
            String teacherName,
            String courseType,
            long lessonId,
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
            int progressSec,
            int progressPercent,
            double progressPercentDecimal,
            int lastPositionSec,
            int watchedSeconds,
            int requiredCoveragePercent,
            boolean unlocked,
            boolean completed,
            List<List<Integer>> watchedRanges,
            LocalDateTime lastLearnAt,
            String subtitleSrtUrl,
            String subtitleVttUrl,
            String aiSummary,
            Long previousLessonId,
            Long nextLessonId
    ) {
    }

    public record LessonPlayAuthResponse(
            long lessonId,
            String vodVideoId,
            String playAuth,
            String playUrl,
            String subtitleSrtUrl,
            String subtitleVttUrl
    ) {
    }

    public record LessonAiAssetResponse(
            long lessonId,
            String transcriptStatus,
            String transcriptProvider,
            boolean transcriptReady,
            String transcriptJsonUrl,
            String subtitleSrtUrl,
            String subtitleVttUrl,
            String aiSummary,
            LocalDateTime transcriptGeneratedAt,
            LocalDateTime summaryGeneratedAt
    ) {
    }

    public record ProgressReportRequest(
            @Min(1) long courseId,
            @Min(1) long lessonId,
            @Min(0) @Max(86400) int progressSec,
            @Min(0) @Max(100) int progressPercent,
            @Min(0) @Max(86400) Integer lastPositionSec,
            @Min(0) @Max(86400) Integer durationSec,
            List<List<Integer>> watchedRanges
    ) {
    }

    public record ProgressReportResponse(
            boolean success,
            LocalDateTime lastLearnAt,
            int progressSec,
            int progressPercent,
            double progressPercentDecimal,
            int lastPositionSec,
            int watchedSeconds,
            boolean completed,
            CertificateItem issuedCertificate,
            boolean certificateJustIssued
    ) {
    }

    public record LessonProgressItem(
            long lessonId,
            int progressSec,
            int progressPercent,
            double progressPercentDecimal,
            int lastPositionSec,
            int watchedSeconds,
            int requiredCoveragePercent,
            boolean unlocked,
            boolean completed,
            LocalDateTime lastLearnAt
    ) {
    }

    public record CourseProgressResponse(
            long courseId,
            int totalLessonCount,
            int learnedLessonCount,
            int overallProgressPercent,
            double overallProgressPercentDecimal,
            Long recentLessonId,
            List<LessonProgressItem> list
    ) {
    }

    public record CertificateItem(
            long id,
            long courseId,
            String courseTitle,
            String courseCoverUrl,
            String certificateNo,
            LocalDateTime completedAt,
            String userName,
            String teacherName
    ) {
    }

    public record CertificateListResponse(
            List<CertificateItem> list
    ) {
    }
}
