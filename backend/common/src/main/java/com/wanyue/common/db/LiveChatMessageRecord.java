package com.wanyue.common.db;

import java.time.LocalDateTime;

public record LiveChatMessageRecord(
        long id,
        long roomId,
        long senderUserId,
        String senderNicknameSnapshot,
        String senderAvatarSnapshot,
        String content,
        String messageType,
        int status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
