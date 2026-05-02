package com.wanyue.common.db;

public record LiveMockChatRecord(
        long id,
        long roomId,
        String nickname,
        String content,
        int sort
) {
}
