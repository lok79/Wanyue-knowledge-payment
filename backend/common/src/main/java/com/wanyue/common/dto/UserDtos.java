package com.wanyue.common.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class UserDtos {
    private UserDtos() {
    }

    public record ProfileResponse(
            long id,
            String mobile,
            String nickname,
            String avatar,
            boolean hasPassword,
            int gender,
            String province,
            String city,
            String district,
            String addressDetail,
            String birthDate,
            List<String> profileTags,
            List<String> customTags,
            boolean onboardingCompleted,
            String roleType,
            int teacherAuthStatus
    ) {
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 64) String nickname,
            @Size(max = 255) String avatar,
            @Min(0) @Max(2) int gender,
            @Size(max = 64) String province,
            @Size(max = 64) String city,
            @Size(max = 64) String district,
            @Size(max = 255) String addressDetail,
            @Size(max = 10) String birthDate,
            @Size(max = 20) List<@NotBlank @Size(max = 12) String> profileTags,
            @Size(max = 30) List<@NotBlank @Size(max = 12) String> customTags,
            Boolean onboardingCompleted
    ) {
    }

    public record AiAvatarPolicyResponse(
            boolean enabled,
            boolean unlimited,
            boolean allowPaid,
            int dailyFreeQuota,
            int priceCredit,
            int todayUsed,
            int todayFreeUsed,
            int todayFreeRemaining,
            int todayPaidUsed,
            int todayCreditSpent,
            int creditBalance
    ) {
    }

    public record AiAvatarGenerateRequest(
            @Size(max = 32) String style,
            @Size(max = 120) String prompt,
            @Size(max = 10) String birthDate,
            @Min(0) @Max(2) Integer gender,
            @Size(max = 30) List<@NotBlank @Size(max = 12) String> profileTags
    ) {
    }

    public record AiAvatarGenerateResponse(
            boolean enabled,
            boolean unlimited,
            boolean allowPaid,
            int dailyFreeQuota,
            int priceCredit,
            int todayUsed,
            int todayFreeUsed,
            int todayFreeRemaining,
            int todayPaidUsed,
            int todayCreditSpent,
            int creditBalance,
            String chargeType,
            int chargedCredit,
            String avatarUrl
    ) {
    }

    public record AiAvatarPromptPreviewResponse(
            String style,
            String prompt,
            String genderHint,
            String ageHint,
            String ageStyleHint,
            String personalityHint,
            String visualStyleHint,
            String moodHint,
            String hobbyHint
    ) {
    }
}
