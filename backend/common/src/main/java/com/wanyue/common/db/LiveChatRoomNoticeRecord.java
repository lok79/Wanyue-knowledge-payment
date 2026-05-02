package com.wanyue.common.db;

import java.time.LocalDateTime;

public record LiveChatRoomNoticeRecord(
        long id,
        long roomId,
        String content,
        long updatedBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
