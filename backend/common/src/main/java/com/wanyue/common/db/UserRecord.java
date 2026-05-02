package com.wanyue.common.db;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record UserRecord(
        long id,
        String mobile,
        String passwordHash,
        String nickname,
        String avatar,
        int gender,
        String province,
        String city,
        String district,
        String addressDetail,
        LocalDate birthDate,
        String profileTags,
        String customTags,
        boolean onboardingCompleted,
        int aiAvatarCredit,
        String roleType,
        int teacherAuthStatus,
        int status,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
