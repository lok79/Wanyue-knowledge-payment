package com.wanyue.common.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class CourseDtos {
    private CourseDtos() {
    }

    public record CategoryItem(
            long id,
            long parentId,
            String name,
            int sort
    ) {
    }

    public record CourseCard(
            long id,
            long teacherId,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            boolean hot,
            long buyCount,
            double avgRating,
            int reviewCount,
            int lessonCount,
            boolean owned,
            String teacherName,
            String categoryName,
            LocalDateTime publishAt
    ) {
    }

    public record HomeBannerItem(
            String id,
            String imageUrl,
            String theme,
            String eyebrow,
            String title,
            String subtitle,
            String chip,
            String corner,
            String linkType,
            String linkValue,
            int sort,
            boolean enabled
    ) {
    }

    public record HomeResponse(
            List<CategoryItem> categories,
            List<HomeBannerItem> promoBanners,
            List<CourseCard> hotCourses,
            List<CourseCard> newestCourses
    ) {
    }

    public record CourseListResponse(
            List<CourseCard> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record CourseDetailResponse(
            long id,
            long teacherId,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            boolean hot,
            long buyCount,
            double avgRating,
            int reviewCount,
            int lessonCount,
            int previewLessonCount,
            boolean owned,
            boolean favorite,
            boolean following,
            String teacherName,
            String categoryName,
            LocalDateTime publishAt
    ) {
    }

    public record CourseLessonItem(
            long id,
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
            boolean previewAvailable,
            boolean isTrial
    ) {
    }

    public record CourseLessonCatalogResponse(
            boolean owned,
            boolean trialEnabled,
            int totalLessonCount,
            int previewLessonCount,
            List<CourseLessonItem> list
    ) {
    }

    public record TeacherCourseUpsertRequest(
            @Min(1) long categoryId,
            @NotBlank @Size(max = 120) String title,
            @NotBlank @Size(max = 255) String coverUrl,
            @NotBlank @Size(max = 32) String courseType,
            @NotBlank @Size(max = 32) String contentForm,
            @Min(0) @Max(100000000) int priceCent,
            @NotBlank @Pattern(regexp = "FREE|PAID", message = "付费类型不合法") String payType,
            boolean trialEnabled,
            boolean hot
    ) {
    }

    public record TeacherCourseOffShelfRequest(
            @Size(max = 500) String reason
    ) {
    }

    public record TeacherLessonUpsertRequest(
            @NotBlank @Pattern(regexp = "VIDEO|AUDIO|TEXT|LIVE|EXTERNAL_VIDEO", message = "课时类型不合法") String lessonType,
            @NotBlank @Size(max = 120) String title,
            @Size(max = 255) String mediaUrl,
            @Size(max = 64) String vodVideoId,
            @Size(max = 20000) String contentHtml,
            @Pattern(regexp = "^$|BILIBILI", message = "外部平台不合法") String externalPlatform,
            @Size(max = 120) String externalRef,
            @Size(max = 500) String externalUrl,
            @Min(0) @Max(86400) int durationSec,
            @Min(0) @Max(9999) int sort,
            @Min(0) @Max(1) int status,
            boolean trial
    ) {
    }

    public record TeacherLessonVideoUploadResponse(
            String videoId,
            String fileName,
            String title
    ) {
    }

    public record TeacherCourseSummary(
            long id,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            boolean hot,
            int status,
            int saleStatus,
            int currentVersionNo,
            String workflowStatus,
            String auditRemark,
            int offShelfStatus,
            String offShelfReason,
            String offShelfAuditRemark,
            Integer draftStatus,
            String draftAuditRemark,
            LocalDateTime offShelfApplyAt,
            long buyCount,
            int lessonCount,
            String categoryName,
            LocalDateTime publishAt,
            LocalDateTime updatedAt
    ) {
    }

    public record TeacherCoursePageResponse(
            List<TeacherCourseSummary> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record TeacherCourseDetailResponse(
            long id,
            long categoryId,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            boolean hot,
            int status,
            int saleStatus,
            int currentVersionNo,
            String workflowStatus,
            String auditRemark,
            int offShelfStatus,
            String offShelfReason,
            String offShelfAuditRemark,
            Integer draftStatus,
            String draftAuditRemark,
            LocalDateTime offShelfApplyAt,
            long buyCount,
            long paidOrderCount,
            long paidAmountCent,
            long recentLearnerCount,
            int lessonCount,
            String teacherName,
            String categoryName,
            LocalDateTime publishAt,
            LocalDateTime updatedAt,
            boolean hasDeletedLearnedLessons,
            List<String> deletedLearnedLessonTitles,
            List<CourseLessonItem> lessons
    ) {
    }

    public record AdminPendingCourseItem(
            long id,
            long teacherId,
            String teacherName,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            boolean hot,
            int status,
            int saleStatus,
            int currentVersionNo,
            int offShelfStatus,
            String offShelfReason,
            LocalDateTime offShelfApplyAt,
            Integer draftStatus,
            String workflowStatus,
            int lessonCount,
            String categoryName,
            LocalDateTime updatedAt
    ) {
    }

    public record AdminPendingCoursePageResponse(
            List<AdminPendingCourseItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record AdminCourseReviewItem(
            long id,
            long teacherId,
            String teacherName,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            boolean hot,
            int status,
            int saleStatus,
            int currentVersionNo,
            int offShelfStatus,
            String offShelfReason,
            LocalDateTime offShelfApplyAt,
            Integer draftStatus,
            String draftAuditRemark,
            int lessonCount,
            String categoryName,
            LocalDateTime updatedAt,
            String requestType,
            String reviewStatus,
            String reviewRemark,
            long buyCount,
            long paidOrderCount,
            long paidAmountCent,
            long recentLearnerCount,
            LocalDateTime auditedAt,
            boolean hasDeletedLearnedLessons,
            List<String> deletedLearnedLessonTitles
    ) {
    }

    public record AdminCourseReviewPageResponse(
            List<AdminCourseReviewItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record AdminCourseAuditRequest(
            @NotBlank @Pattern(regexp = "PASS|REJECT", message = "审核动作不合法") String action,
            @Size(max = 500) String remark
    ) {
    }
}
