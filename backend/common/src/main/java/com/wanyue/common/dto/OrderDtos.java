package com.wanyue.common.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class OrderDtos {
    private OrderDtos() {
    }

    public record CartAddRequest(
            @Min(1) long courseId
    ) {
    }

    public record CartUpdateRequest(
            @NotNull Boolean selected
    ) {
    }

    public record CartBatchDeleteRequest(
            @NotNull
            @Size(min = 1, max = 50)
            List<@Min(1) Long> itemIds
    ) {
    }

    public record CartItemResponse(
            long id,
            long courseId,
            String courseTitle,
            String coverUrl,
            String teacherName,
            int priceCent,
            int courseStatus,
            boolean selected,
            boolean orderable,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record CartListResponse(
            List<CartItemResponse> list,
            long total,
            long selectedCount,
            int selectedAmountCent
    ) {
    }

    public record OrderCreateRequest(
            @NotBlank
            @Pattern(regexp = "cart|direct", message = "下单来源不合法")
            String source,
            @Size(max = 50)
            List<@Min(1) Long> itemIds,
            @Min(1) Long courseId
    ) {
    }

    public record OrderItemResponse(
            long courseId,
            String courseTitle,
            int priceCent
    ) {
    }

    public record RefundApplyRequest(
            @NotBlank
            @Pattern(regexp = "TOO_DIFFICULT|NOT_AS_EXPECTED|NO_TIME_TO_LEARN|CONTENT_QUALITY|OTHER", message = "退款原因不合法")
            String reasonCode
    ) {
    }

    public record RefundApplySummaryResponse(
            long id,
            String reasonCode,
            String reasonLabel,
            int auditStatus,
            int refundStatus,
            String auditRemark,
            String failReason,
            LocalDateTime appliedAt,
            LocalDateTime auditedAt,
            LocalDateTime refundedAt,
            LocalDateTime updatedAt
    ) {
    }

    public record OrderSummaryResponse(
            long id,
            String orderNo,
            int orderStatus,
            int totalAmountCent,
            int payAmountCent,
            int payStatus,
            int courseCount,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime expireAt,
            long remainingSeconds,
            boolean closable,
            boolean refundable,
            RefundApplySummaryResponse refundApply,
            List<OrderItemResponse> items
    ) {
    }

    public record OrderDetailResponse(
            long id,
            String orderNo,
            int orderStatus,
            int totalAmountCent,
            int payAmountCent,
            int payStatus,
            int courseCount,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime expireAt,
            long remainingSeconds,
            boolean closable,
            boolean refundable,
            RefundApplySummaryResponse refundApply,
            List<OrderItemResponse> items
    ) {
    }

    public record OrderListResponse(
            List<OrderSummaryResponse> list,
            long total
    ) {
    }

    public record ActionResponse(
            boolean success
    ) {
    }
}
