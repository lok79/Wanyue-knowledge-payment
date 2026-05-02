package com.wanyue.common.db;

import java.time.LocalDateTime;

public record TeacherAuthPendingRecord(
        long id,
        long userId,
        String mobile,
        String nickname,
        String realName,
        String intro,
        String certFiles,
        LocalDateTime createdAt
) {
}
