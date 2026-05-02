package com.wanyue.common.db;

import java.time.LocalDateTime;

public record PaymentRecord(
        long id,
        String orderNo,
        String payNo,
        String thirdTradeNo,
        int channel,
        int amountCent,
        int payStatus,
        String callbackPayload,
        LocalDateTime callbackAt,
        LocalDateTime createdAt
) {
}
