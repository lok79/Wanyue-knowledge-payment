package com.wanyue.common.db;

import java.time.LocalDateTime;

public record RefundApplyRecord(
        long id,
        long orderId,
        String orderNo,
        long userId,
        String reasonCode,
        int auditStatus,
        int refundStatus,
        String auditRemark,
        String failReason,
        Long operatorId,
        String refundNo,
        Integer channel,
        int refundAmountCent,
        String thirdRefundNo,
        String refundPayload,
        LocalDateTime appliedAt,
        LocalDateTime auditedAt,
        LocalDateTime refundedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
