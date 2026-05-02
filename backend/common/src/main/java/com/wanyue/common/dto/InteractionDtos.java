package com.wanyue.common.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class InteractionDtos {
    private InteractionDtos() {
    }

    public record ToggleResponse(
            boolean active
    ) {
    }

    public record ActionResponse(
            boolean success
    ) {
    }

    public record FavoriteToggleRequest(
            @Min(1) long courseId
    ) {
    }

    public record FavoriteItem(
            long id,
            long courseId,
            String title,
            String coverUrl,
            long teacherId,
            String teacherName,
            int priceCent,
            LocalDateTime createdAt
    ) {
    }

    public record FavoriteListResponse(
            List<FavoriteItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record FollowToggleRequest(
            @Min(1) long targetUserId
    ) {
    }

    public record MessageItem(
            long id,
            String bizType,
            Long bizId,
            String title,
            String content,
            boolean read,
            LocalDateTime createdAt
    ) {
    }

    public record MessageListResponse(
            List<MessageItem> list,
            long total,
            long unreadCount,
            int page,
            int pageSize
    ) {
    }

    public record MessageReadRequest(
            List<Long> messageIds,
            boolean all
    ) {
    }

    public record NewsItem(
            long id,
            String title,
            String summary,
            String coverUrl,
            LocalDateTime publishAt
    ) {
    }

    public record NewsListResponse(
            List<NewsItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record NewsDetailResponse(
            long id,
            String title,
            String summary,
            String coverUrl,
            String contentHtml,
            LocalDateTime publishAt
    ) {
    }

    public record FeedbackCreateRequest(
            @NotBlank @Size(max = 1000, message = "反馈内容不能超过 1000 字") String content,
            List<@Size(max = 500) String> imageUrls
    ) {
    }

    public record FeedbackCreateResponse(
            long id,
            int status,
            LocalDateTime createdAt
    ) {
    }

    public record ReportCreateRequest(
            @NotBlank @Size(max = 20, message = "举报类型不能为空") String reportType,
            @Min(0) long targetTeacherId,
            @Min(0) long targetCourseId,
            @NotBlank @Size(max = 32, message = "举报原因不能为空") String reasonCode,
            @NotBlank @Size(max = 64, message = "举报原因文本不能超过 64 字") String reasonText,
            @NotBlank @Size(max = 1000, message = "举报描述不能超过 1000 字") String content,
            List<@Size(max = 500) String> evidenceUrls
    ) {
    }

    public record ReportProcessRequest(
            @Min(0) int status,
            @Size(max = 500, message = "处理备注不能超过 500 字") String adminRemark
    ) {
    }

    public record ReportAppealRequest(
            @NotBlank @Size(max = 1000, message = "申诉内容不能超过 1000 字") String content,
            List<@Size(max = 500) String> evidenceUrls
    ) {
    }

    public record ReportItem(
            long id,
            long reporterUserId,
            String reporterNicknameSnapshot,
            String reportType,
            long targetTeacherId,
            Long targetCourseId,
            String targetTeacherNameSnapshot,
            String targetCourseTitleSnapshot,
            String reasonCode,
            String reasonText,
            String content,
            List<String> evidenceUrls,
            int status,
            String adminRemark,
            Long handledBy,
            LocalDateTime handledAt,
            int appealStatus,
            String appealContent,
            List<String> appealEvidenceUrls,
            LocalDateTime appealSubmittedAt,
            LocalDateTime createdAt
    ) {
    }

    public record ReportCreateResponse(
            long id,
            int status,
            LocalDateTime createdAt
    ) {
    }

    public record ReportListResponse(
            List<ReportItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    // ===== 课程评分 =====

    public record ReviewCreateRequest(
            @Min(1) long courseId,
            @Min(0) @Max(5) int rating,
            @Size(max = 200) String tags,
            @Size(max = 500) String content
    ) {}

    public record ReviewItem(
            long id,
            long userId,
            String nickname,
            String avatar,
            int rating,
            String tags,
            String content,
            LocalDateTime createdAt
    ) {}

    public record ReviewListResponse(
            List<ReviewItem> list,
            long total,
            int page,
            int pageSize,
            double avgRating,
            int reviewCount,
            java.util.Map<Integer, Long> ratingDistribution
    ) {}

    public record ReviewSummary(
            double avgRating,
            int reviewCount,
            java.util.Map<Integer, Long> ratingDistribution
    ) {}

    public record MyReviewStatus(
            boolean reviewed,
            ReviewItem review
    ) {}

    public record AdminNewsUpsertRequest(
            @NotBlank @Size(max = 200, message = "资讯标题不能超过 200 字") String title,
            @Size(max = 500, message = "资讯摘要不能超过 500 字") String summary,
            @Size(max = 255, message = "封面地址不能超过 255 字") String coverUrl,
            @NotBlank @Size(max = 20000, message = "资讯正文不能超过 20000 字") String contentHtml,
            @Min(0) int status
    ) {
    }
}
