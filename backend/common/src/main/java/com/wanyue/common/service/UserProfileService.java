package com.wanyue.common.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.UserDtos.ProfileResponse;
import com.wanyue.common.dto.UserDtos.UpdateProfileRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

@Service
public class UserProfileService {
    private static final List<String> BUILTIN_PROFILE_TAGS = List.of(
            "在校生",
            "考研党",
            "职场新人",
            "转行中",
            "自由职业",
            "宝妈",
            "创业者",
            "教师",
            "公务员备考",
            "兴趣学习者",
            "提升成绩",
            "考证上岸",
            "求职面试",
            "升职加薪",
            "副业变现",
            "兴趣提升",
            "个人成长",
            "学霸",
            "学渣",
            "自律",
            "拖延症",
            "行动派",
            "慢热型",
            "卷王",
            "夜猫子",
            "直播课",
            "录播课",
            "图文专栏",
            "训练营",
            "题库练习",
            "1对1答疑"
    );
    private static final int MAX_PROFILE_TAGS = 20;
    private static final int MAX_CUSTOM_TAGS = 30;
    private static final int MAX_TAG_LENGTH = 12;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public UserProfileService(UserRepository userRepository, ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    public ProfileResponse getProfile(long userId) {
        UserRecord user = requireActiveUser(userId);
        return toProfile(user);
    }

    public ProfileResponse updateProfile(long userId, UpdateProfileRequest request) {
        requireActiveUser(userId);
        NormalizedProfileTags normalizedTags = normalizeProfileTags(request.profileTags(), request.customTags());
        userRepository.updateProfile(
                userId,
                request.nickname().trim(),
                blankToNull(request.avatar()),
                request.gender(),
                blankToNull(request.province()),
                blankToNull(request.city()),
                blankToNull(request.district()),
                blankToNull(request.addressDetail()),
                parseBirthDate(request.birthDate()),
                safeJson(normalizedTags.selectedTags()),
                safeJson(normalizedTags.customTags()),
                Boolean.TRUE.equals(request.onboardingCompleted()) ? Boolean.TRUE : null
        );
        return getProfile(userId);
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private ProfileResponse toProfile(UserRecord user) {
        NormalizedProfileTags normalizedTags = normalizeStoredProfileTags(user.profileTags(), user.customTags());
        return new ProfileResponse(
                user.id(),
                user.mobile(),
                user.nickname(),
                user.avatar(),
                user.passwordHash() != null && !user.passwordHash().isBlank(),
                user.gender(),
                user.province(),
                user.city(),
                user.district(),
                user.addressDetail(),
                formatBirthDate(user.birthDate()),
                normalizedTags.selectedTags(),
                normalizedTags.customTags(),
                user.onboardingCompleted(),
                user.roleType(),
                user.teacherAuthStatus()
        );
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private LocalDate parseBirthDate(String value) {
        String normalized = blankToNull(value);
        if (normalized == null) {
            return null;
        }
        try {
            LocalDate birthDate = LocalDate.parse(normalized, DATE_FORMATTER);
            if (birthDate.isAfter(LocalDate.now())) {
                throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, "出生日期不能晚于今天");
            }
            return birthDate;
        } catch (DateTimeParseException ex) {
            throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, "出生日期格式应为 YYYY-MM-DD");
        }
    }

    private String formatBirthDate(LocalDate value) {
        if (value == null) {
            return null;
        }
        return DATE_FORMATTER.format(value);
    }

    private NormalizedProfileTags normalizeProfileTags(List<String> selectedTags, List<String> customTags) {
        List<String> normalizedSelectedTags = normalizeIncomingTagList(selectedTags, MAX_PROFILE_TAGS, "个人标签最多选择 20 个");
        List<String> normalizedCustomTags = normalizeIncomingTagList(customTags, MAX_CUSTOM_TAGS, "自定义标签最多保留 30 个");
        LinkedHashSet<String> mergedCustomTags = new LinkedHashSet<>(normalizedCustomTags);
        for (String tag : normalizedSelectedTags) {
            if (!BUILTIN_PROFILE_TAGS.contains(tag)) {
                mergedCustomTags.add(tag);
                if (mergedCustomTags.size() > MAX_CUSTOM_TAGS) {
                    throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, "自定义标签最多保留 30 个");
                }
            }
        }
        return new NormalizedProfileTags(List.copyOf(normalizedSelectedTags), List.copyOf(mergedCustomTags));
    }

    private NormalizedProfileTags normalizeStoredProfileTags(String selectedTagsJson, String customTagsJson) {
        List<String> normalizedSelectedTags = parseTagList(selectedTagsJson, MAX_PROFILE_TAGS);
        LinkedHashSet<String> mergedCustomTags = new LinkedHashSet<>(parseTagList(customTagsJson, MAX_CUSTOM_TAGS));
        for (String tag : normalizedSelectedTags) {
            if (!BUILTIN_PROFILE_TAGS.contains(tag) && mergedCustomTags.size() < MAX_CUSTOM_TAGS) {
                mergedCustomTags.add(tag);
            }
        }
        return new NormalizedProfileTags(normalizedSelectedTags, List.copyOf(mergedCustomTags));
    }

    private List<String> normalizeIncomingTagList(List<String> tags, int limit, String limitMessage) {
        if (tags == null || tags.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String tag : tags) {
            String sanitized = sanitizeTag(tag);
            if (sanitized == null) {
                continue;
            }
            normalized.add(sanitized);
            if (normalized.size() > limit) {
                throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, limitMessage);
            }
        }
        return new ArrayList<>(normalized);
    }

    private List<String> parseTagList(String json, int limit) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<?> parsed = objectMapper.readValue(json, List.class);
            LinkedHashSet<String> normalized = new LinkedHashSet<>();
            for (Object item : parsed) {
                if (!(item instanceof String text)) {
                    continue;
                }
                String sanitized = sanitizeTag(text);
                if (sanitized != null) {
                    normalized.add(sanitized);
                    if (normalized.size() >= limit) {
                        break;
                    }
                }
            }
            return new ArrayList<>(normalized);
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String sanitizeTag(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_TAG_LENGTH) {
            throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, "单个标签最多 12 个字符");
        }
        return trimmed;
    }

    private String safeJson(List<String> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize user profile tags", ex);
        }
    }

    private record NormalizedProfileTags(List<String> selectedTags, List<String> customTags) {
    }
}
