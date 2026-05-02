package com.wanyue.common.db;

import java.time.LocalDateTime;

public record LiveChatMuteRecord(
        long id,
        long roomId,
        long userId,
        LocalDateTime mutedUntil,
        long mutedBy,
        String reason,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
