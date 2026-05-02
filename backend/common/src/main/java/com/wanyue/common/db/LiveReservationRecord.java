package com.wanyue.common.db;

import java.time.LocalDateTime;

public record LiveReservationRecord(
        long id,
        long roomId,
        long userId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
