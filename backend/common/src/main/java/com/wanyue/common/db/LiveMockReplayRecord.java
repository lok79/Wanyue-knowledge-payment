package com.wanyue.common.db;

public record LiveMockReplayRecord(
        long id,
        long roomId,
        String replayTitle,
        String coverUrl,
        String jumpUrl
) {
}
