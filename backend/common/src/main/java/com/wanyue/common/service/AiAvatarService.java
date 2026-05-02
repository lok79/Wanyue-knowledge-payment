package com.wanyue.common.service;

import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.AiAvatarDailyUsageRecord;
import com.wanyue.common.db.AiAvatarUsageRepository;
import com.wanyue.common.db.M09Repository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.UserDtos.AiAvatarGenerateRequest;
import com.wanyue.common.dto.UserDtos.AiAvatarGenerateResponse;
import com.wanyue.common.dto.UserDtos.AiAvatarPolicyResponse;
import com.wanyue.common.dto.UserDtos.AiAvatarPromptPreviewResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

@Service
public class AiAvatarService {
    private static final String CONFIG_ENABLED = "ai.avatar.enabled";
    private static final String CONFIG_UNLIMITED = "ai.avatar.unlimited";
    private static final String CONFIG_ALLOW_PAID = "ai.avatar.allow_paid";
    private static final String CONFIG_DAILY_FREE_QUOTA = "ai.avatar.daily_free_quota";
    private static final String CONFIG_PRICE_CREDIT = "ai.avatar.price_credit";

    private final UserRepository userRepository;
    private final M09Repository m09Repository;
    private final AiAvatarUsageRepository aiAvatarUsageRepository;
    private final TencentHunyuanImageService tencentHunyuanImageService;

    public AiAvatarService(
            UserRepository userRepository,
            M09Repository m09Repository,
            AiAvatarUsageRepository aiAvatarUsageRepository,
            TencentHunyuanImageService tencentHunyuanImageService
    ) {
        this.userRepository = userRepository;
        this.m09Repository = m09Repository;
        this.aiAvatarUsageRepository = aiAvatarUsageRepository;
        this.tencentHunyuanImageService = tencentHunyuanImageService;
    }

    public AiAvatarPolicyResponse getPolicy(long userId) {
        UserRecord user = requireActiveUser(userId);
        AiAvatarConfig config = loadConfig();
        AiAvatarDailyUsageRecord usage = findOrDefaultUsage(userId, LocalDate.now());
        return toPolicyResponse(config, usage, user.aiAvatarCredit());
    }

    public AiAvatarPromptPreviewResponse previewPrompt(long userId, AiAvatarGenerateRequest request) {
        requireActiveUser(userId);
        AvatarPromptPlan promptPlan = buildAvatarPromptPlan(request);
        return new AiAvatarPromptPreviewResponse(
                promptPlan.style(),
                promptPlan.prompt(),
                promptPlan.genderHint(),
                promptPlan.ageLabel(),
                promptPlan.ageStyleHint(),
                promptPlan.personalityHint(),
                promptPlan.visualStyleHint(),
                promptPlan.moodHint(),
                promptPlan.hobbyHint()
        );
    }

    @Transactional
    public AiAvatarGenerateResponse consumeGenerate(long userId, AiAvatarGenerateRequest request) {
        UserRecord user = requireActiveUser(userId);
        AiAvatarConfig config = loadConfig();
        if (!config.enabled()) {
            throw AppException.forbidden(ErrorCodes.AI_AVATAR_DISABLED, "AI 头像生成功能暂未开放");
        }

        LocalDate today = LocalDate.now();
        aiAvatarUsageRepository.ensureDailyRow(userId, today);
        AiAvatarDailyUsageRecord usage = aiAvatarUsageRepository.findDailyUsageForUpdate(userId, today)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.SYSTEM_ERROR, "AI头像配额记录初始化失败"));

        String chargeType;
        int chargedCredit = 0;
        if (config.unlimited()) {
            chargeType = "FREE";
        } else if (usage.freeCount() < config.dailyFreeQuota()) {
            chargeType = "FREE";
        } else {
            if (!config.allowPaid()) {
                throw AppException.badRequest(ErrorCodes.AI_AVATAR_QUOTA_EXCEEDED,
                        "今日 AI 头像免费次数已用完，请明日再试");
            }
            chargedCredit = Math.max(config.priceCredit(), 0);
            if (chargedCredit > 0 && user.aiAvatarCredit() < chargedCredit) {
                throw AppException.badRequest(ErrorCodes.AI_AVATAR_CREDIT_NOT_ENOUGH, "积分不足，暂无法继续生成");
            }
            chargeType = "PAID";
        }

        String avatarUrl = generateAvatarUrl(userId, request);

        if ("PAID".equals(chargeType) && chargedCredit > 0) {
            boolean deducted = userRepository.decreaseAiAvatarCredit(userId, chargedCredit);
            if (!deducted) {
                throw AppException.badRequest(ErrorCodes.AI_AVATAR_CREDIT_NOT_ENOUGH, "积分不足，暂无法继续生成");
            }
        }
        if ("PAID".equals(chargeType)) {
            aiAvatarUsageRepository.incrementPaidUsage(userId, today, chargedCredit);
        } else {
            aiAvatarUsageRepository.incrementFreeUsage(userId, today);
        }

        AiAvatarDailyUsageRecord latestUsage = aiAvatarUsageRepository.findDailyUsage(userId, today)
                .orElse(findOrDefaultUsage(userId, today));
        int latestCreditBalance = userRepository.findById(userId).map(UserRecord::aiAvatarCredit).orElse(0);

        AiAvatarPolicyResponse policy = toPolicyResponse(config, latestUsage, latestCreditBalance);
        return new AiAvatarGenerateResponse(
                policy.enabled(),
                policy.unlimited(),
                policy.allowPaid(),
                policy.dailyFreeQuota(),
                policy.priceCredit(),
                policy.todayUsed(),
                policy.todayFreeUsed(),
                policy.todayFreeRemaining(),
                policy.todayPaidUsed(),
                policy.todayCreditSpent(),
                policy.creditBalance(),
                chargeType,
                chargedCredit,
                avatarUrl
        );
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private AiAvatarDailyUsageRecord findOrDefaultUsage(long userId, LocalDate usageDate) {
        return aiAvatarUsageRepository.findDailyUsage(userId, usageDate)
                .orElse(new AiAvatarDailyUsageRecord(userId, usageDate, 0, 0, 0, 0));
    }

    private AiAvatarConfig loadConfig() {
        boolean enabled = parseBoolean(readConfigValue(CONFIG_ENABLED), true);
        boolean unlimited = parseBoolean(readConfigValue(CONFIG_UNLIMITED), true);
        boolean allowPaid = parseBoolean(readConfigValue(CONFIG_ALLOW_PAID), false);
        int dailyFreeQuota = clamp(parseInteger(readConfigValue(CONFIG_DAILY_FREE_QUOTA), 1), 0, 99);
        int priceCredit = clamp(parseInteger(readConfigValue(CONFIG_PRICE_CREDIT), 20), 0, 100000);
        return new AiAvatarConfig(enabled, unlimited, allowPaid, dailyFreeQuota, priceCredit);
    }

    private AiAvatarPolicyResponse toPolicyResponse(AiAvatarConfig config, AiAvatarDailyUsageRecord usage, int creditBalance) {
        int freeRemaining = config.unlimited() ? Integer.MAX_VALUE : Math.max(config.dailyFreeQuota() - usage.freeCount(), 0);
        return new AiAvatarPolicyResponse(
                config.enabled(),
                config.unlimited(),
                config.allowPaid(),
                config.dailyFreeQuota(),
                config.priceCredit(),
                usage.totalCount(),
                usage.freeCount(),
                freeRemaining,
                usage.paidCount(),
                usage.paidCredit(),
                Math.max(creditBalance, 0)
        );
    }

    private String generateAvatarUrl(long userId, AiAvatarGenerateRequest request) {
        if (!tencentHunyuanImageService.configured()) {
            throw AppException.badRequest(ErrorCodes.AI_AVATAR_CONFIG_INVALID, "腾讯混元未配置，请联系管理员");
        }
        AvatarPromptPlan promptPlan = buildAvatarPromptPlan(request);
        try {
            return tencentHunyuanImageService.generateAvatarAndPersist(userId, promptPlan.prompt(), promptPlan.style());
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw AppException.badRequest(ErrorCodes.AI_AVATAR_PROVIDER_FAILED, "AI 头像生成失败，请稍后重试");
        }
    }

    private AvatarPromptPlan buildAvatarPromptPlan(AiAvatarGenerateRequest request) {
        List<String> tags = normalizeTags(request == null ? null : request.profileTags());
        int gender = request == null || request.gender() == null ? 0 : request.gender();
        int age = parseAge(request == null ? null : request.birthDate());
        String genderHint = switch (gender) {
            case 1 -> "男性";
            case 2 -> "女性";
            default -> "中性";
        };
        String ageStyleHint = inferAgeStyle(age);
        String ageLabel = inferAgeLabel(age);
        String personalityHint = inferPersonality(tags);
        String visualStyleHint = inferVisualStyle(tags);
        String hobbyHint = inferAccessoryHintFromPersonality(personalityHint);
        String moodHint = inferMoodHint(tags);

        String style = joinBySeparator(List.of("二次元2D动画风", "日系平面插画", ageStyleHint, visualStyleHint, personalityHint), "，");
        String extraPrompt = request == null ? "" : safeText(request.prompt(), 120);
        String finalPrompt = joinBySeparator(List.of(
                "二次元2D动画风头像，日系平面插画，赛璐璐上色，清晰描边，单人半身，正脸，五官精致，背景简洁",
                "角色性别：" + genderHint,
                "年龄定位：" + ageLabel,
                "年龄风格：" + ageStyleHint,
                "人物气质：" + personalityHint,
                "视觉风格：" + visualStyleHint,
                "氛围：" + moodHint,
                "配饰建议：" + hobbyHint,
                "风格限制：禁止3D渲染感、禁止写实摄影感、禁止厚重真实皮肤纹理",
                extraPrompt
        ), "；");
        return new AvatarPromptPlan(
                style,
                finalPrompt,
                genderHint,
                ageLabel,
                ageStyleHint,
                personalityHint,
                visualStyleHint,
                moodHint,
                hobbyHint
        );
    }

    private List<String> normalizeTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String tag : tags) {
            String value = safeText(tag, 24);
            if (!value.isBlank()) {
                unique.add(value);
            }
        }
        return new ArrayList<>(unique);
    }

    private String inferPersonality(List<String> tags) {
        boolean cool = hasAny(tags, "学霸", "自律", "卷王", "职场新人", "公务员备考", "考研党");
        boolean warm = hasAny(tags, "宝妈", "兴趣学习者", "行动派", "直播课", "1对1答疑");
        boolean calm = hasAny(tags, "慢热型", "拖延症", "夜猫子", "录播课", "图文专栏");
        if (cool && warm) {
            return "外冷内热，理性中带亲和";
        }
        if (cool) {
            return "冷静克制，专注自律";
        }
        if (warm) {
            return "热情开朗，积极社交";
        }
        if (calm) {
            return "温和慢热，沉稳细腻";
        }
        return "自然亲和，积极向上";
    }

    private String inferVisualStyle(List<String> tags) {
        if (hasAny(tags, "学霸", "考研党", "公务员备考", "提升成绩", "考证上岸")) {
            return "学院感，干净线条，低饱和配色";
        }
        if (hasAny(tags, "副业变现", "升职加薪", "职场新人", "创业者")) {
            return "都市时尚，简洁高级，轻商务感";
        }
        if (hasAny(tags, "兴趣提升", "个人成长", "兴趣学习者", "图文专栏")) {
            return "文艺清新，柔和光影，治愈感";
        }
        if (hasAny(tags, "直播课", "训练营", "行动派")) {
            return "活力明亮，对比鲜明，动态感";
        }
        return "清爽现代，柔光质感";
    }

    private String inferAccessoryHintFromPersonality(String personalityHint) {
        if (personalityHint == null || personalityHint.isBlank()) {
            return "由模型根据人物气质自由设计，不强制指定具体配饰";
        }
        return "由模型根据“" + personalityHint + "”自由选择最匹配的配饰，不强制指定手机/耳机等具体元素";
    }

    private String inferMoodHint(List<String> tags) {
        if (hasAny(tags, "卷王", "学霸", "自律")) {
            return "自信、清醒、专注";
        }
        if (hasAny(tags, "行动派", "兴趣提升", "个人成长")) {
            return "积极、热情、阳光";
        }
        if (hasAny(tags, "慢热型", "夜猫子", "拖延症")) {
            return "安静、松弛、温柔";
        }
        return "明快、友好";
    }

    private int parseAge(String birthDate) {
        if (birthDate == null || birthDate.isBlank()) {
            return -1;
        }
        try {
            LocalDate birthday = LocalDate.parse(birthDate.trim());
            LocalDate today = LocalDate.now();
            if (birthday.isAfter(today)) {
                return -1;
            }
            return Math.max(0, Period.between(birthday, today).getYears());
        } catch (DateTimeParseException ex) {
            return -1;
        }
    }

    private String inferAgeLabel(int age) {
        if (age < 0) {
            return "未知年龄";
        }
        if (age < 28) {
            return age + "岁，青年";
        }
        if (age <= 40) {
            return age + "岁，青壮年";
        }
        return age + "岁，成熟";
    }

    private String inferAgeStyle(int age) {
        if (age < 0) {
            return "自然亲和";
        }
        if (age < 28) {
            return "青春灵动，清新明亮";
        }
        if (age <= 40) {
            return "实干利落，简洁有力量";
        }
        return "成熟稳重，质感高级";
    }

    private boolean hasAny(List<String> tags, String... candidates) {
        if (tags == null || tags.isEmpty()) {
            return false;
        }
        for (String candidate : candidates) {
            for (String tag : tags) {
                if (tag.equalsIgnoreCase(candidate)) {
                    return true;
                }
            }
        }
        return false;
    }

    private String safeText(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String normalized = value.trim().replace('\n', ' ').replace('\r', ' ');
        if (normalized.length() <= maxLength) {
            return normalized;
        }
        return normalized.substring(0, maxLength);
    }

    private String joinBySeparator(List<String> values, String separator) {
        List<String> normalized = new ArrayList<>();
        for (String value : values) {
            String text = value == null ? "" : value.trim();
            if (!text.isBlank()) {
                normalized.add(text);
            }
        }
        return String.join(separator, normalized);
    }

    private String readConfigValue(String key) {
        return m09Repository.findSystemConfigByKey(key)
                .map(item -> item.configValue() == null ? "" : item.configValue().trim())
                .orElse("");
    }

    private boolean parseBoolean(String value, boolean defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        String normalized = value.trim().toLowerCase();
        if ("true".equals(normalized) || "1".equals(normalized) || "yes".equals(normalized) || "on".equals(normalized)) {
            return true;
        }
        if ("false".equals(normalized) || "0".equals(normalized) || "no".equals(normalized) || "off".equals(normalized)) {
            return false;
        }
        return defaultValue;
    }

    private int parseInteger(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private int clamp(int value, int min, int max) {
        return Math.min(Math.max(value, min), max);
    }

    private record AiAvatarConfig(
            boolean enabled,
            boolean unlimited,
            boolean allowPaid,
            int dailyFreeQuota,
            int priceCredit
    ) {
    }

    private record AvatarPromptPlan(
            String style,
            String prompt,
            String genderHint,
            String ageLabel,
            String ageStyleHint,
            String personalityHint,
            String visualStyleHint,
            String moodHint,
            String hobbyHint
    ) {
    }
}
