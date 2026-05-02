package com.wanyue.common.db;

import java.time.LocalDateTime;

public record CourseCategoryRecord(
        long id,
        long parentId,
        String name,
        int sort,
        int status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
