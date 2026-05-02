package com.wanyue.common.db;

import java.time.LocalDateTime;

public record OrderRecord(
        long id,
        String orderNo,
        long userId,
        int orderStatus,
        int totalAmountCent,
        int payAmountCent,
        int payStatus,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
