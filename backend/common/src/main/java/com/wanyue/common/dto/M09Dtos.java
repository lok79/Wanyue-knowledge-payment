package com.wanyue.common.dto;

import com.wanyue.common.dto.CourseDtos.HomeBannerItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class M09Dtos {
    private M09Dtos() {
    }

    public record TeacherStudentItem(
            long userId,
            String mobile,
            String nickname,
            String avatar,
            long courseId,
            String courseTitle,
            LocalDateTime boughtAt,
            LocalDateTime lastLearnAt,
            int maxProgressPercent
    ) {
    }

    public record TeacherStudentsResponse(
            List<TeacherStudentItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record TeacherIncomeByCourseItem(
            long courseId,
            String courseTitle,
            long paidOrderCount,
            long studentCount,
            long revenueCent
    ) {
    }

    public record TeacherIncomeOrderItem(
            long orderId,
            String orderNo,
            String nickname,
            String courseTitle,
            int priceCent,
            LocalDateTime paidAt
    ) {
    }

    public record TeacherIncomeTrendItem(
            String date,
            long revenueCent,
            long paidOrderCount,
            long newUserCount
    ) {
    }

    public record TeacherIncomeStatsResponse(
            long totalRevenueCent,
            long monthRevenueCent,
            long paidOrderCount,
            long studentCount,
            List<TeacherIncomeByCourseItem> byCourse,
            List<TeacherIncomeOrderItem> recentOrders,
            List<TeacherIncomeTrendItem> trend
    ) {
    }

    public record TeacherProfileRequest(
            @NotBlank @Size(max = 64) String displayName,
            @Size(max = 255) String avatarUrl,
            @Size(max = 1000) String intro,
            @Size(max = 500) String tags
    ) {
    }

    public record TeacherProfileResponse(
            long teacherId,
            String displayName,
            String avatarUrl,
            String intro,
            String tags,
            LocalDateTime updatedAt
    ) {
    }

    public record AdminUserItem(
            long id,
            String mobile,
            String nickname,
            String avatar,
            String roleType,
            int teacherAuthStatus,
            int status,
            LocalDateTime lastLoginAt,
            LocalDateTime createdAt
    ) {
    }

    public record AdminUserPageResponse(
            List<AdminUserItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record AdminUserBanRequest(
            @NotNull Boolean banned,
            @Size(max = 500) String reason
    ) {
    }

    public record AdminOrderItem(
            long id,
            String orderNo,
            long userId,
            String mobile,
            String nickname,
            int orderStatus,
            int payStatus,
            int totalAmountCent,
            int payAmountCent,
            int courseCount,
            String courseTitles,
            Long refundApplyId,
            String refundReasonCode,
            int refundAuditStatus,
            int refundStatus,
            String refundAuditRemark,
            String refundFailReason,
            LocalDateTime refundAppliedAt,
            LocalDateTime refundUpdatedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record AdminOrderPageResponse(
            List<AdminOrderItem> list,
            long total,
            int page,
            int pageSize
    ) {
    }

    public record AdminRefundAuditRequest(
            @NotBlank
            @Pattern(regexp = "PASS|REJECT", message = "审核动作不合法")
            String action,
            @Size(max = 500) String remark
    ) {
    }

    public record SystemConfigItem(
            String configKey,
            String configValue,
            String remark,
            LocalDateTime updatedAt
    ) {
    }

    public record SystemConfigUpsertItem(
            @NotBlank @Size(max = 100) String configKey,
            @NotBlank @Size(max = 2000) String configValue,
            @Size(max = 500) String remark
    ) {
    }

    public record SystemConfigUpdateRequest(
            @NotEmpty List<@Valid SystemConfigUpsertItem> items
    ) {
    }

    public record SystemConfigResponse(
            List<SystemConfigItem> list
    ) {
    }

    public record HomeBannerConfigResponse(
            List<HomeBannerItem> list
    ) {
    }

    public record HomeBannerUpsertItem(
            @Size(max = 64) String id,
            @NotBlank @Size(max = 500) String imageUrl,
            @NotBlank @Pattern(regexp = "gold|rose|blue", message = "主题风格不合法") String theme,
            @Size(max = 32) String eyebrow,
            @NotBlank @Size(max = 32) String title,
            @Size(max = 120) String subtitle,
            @Size(max = 24) String chip,
            @Size(max = 16) String corner,
            @NotBlank @Pattern(regexp = "NONE|COURSE_LIST|LIVE_SQUARE|NEWS_LIST|CUSTOM_PATH", message = "跳转类型不合法") String linkType,
            @Size(max = 500) String linkValue,
            @NotNull Integer sort,
            @NotNull Boolean enabled
    ) {
    }

    public record HomeBannerUpdateRequest(
            @NotNull List<@Valid HomeBannerUpsertItem> items
    ) {
    }

    public record AdminDashboardOverviewResponse(
            long userCount,
            long teacherCount,
            long courseCount,
            long pendingCourseCount,
            long pendingTeacherAuthCount,
            long paidOrderCount,
            long revenueCent,
            long todayRevenueCent,
            long newsCount,
            List<DashboardTrendItem> revenueTrend
    ) {
    }

    public record DashboardTrendItem(
            String date,
            long revenueCent,
            long paidOrderCount,
            long newUserCount
    ) {
    }
}
