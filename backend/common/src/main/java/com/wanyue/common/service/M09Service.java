package com.wanyue.common.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.api.RoleConstants;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.M09Repository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.CourseDtos.HomeBannerItem;
import com.wanyue.common.dto.M09Dtos.AdminDashboardOverviewResponse;
import com.wanyue.common.dto.M09Dtos.HomeBannerConfigResponse;
import com.wanyue.common.dto.M09Dtos.HomeBannerUpdateRequest;
import com.wanyue.common.dto.M09Dtos.HomeBannerUpsertItem;
import com.wanyue.common.dto.M09Dtos.AdminOrderPageResponse;
import com.wanyue.common.dto.M09Dtos.AdminRefundAuditRequest;
import com.wanyue.common.dto.M09Dtos.AdminUserBanRequest;
import com.wanyue.common.dto.M09Dtos.AdminUserItem;
import com.wanyue.common.dto.M09Dtos.AdminUserPageResponse;
import com.wanyue.common.dto.M09Dtos.SystemConfigResponse;
import com.wanyue.common.dto.M09Dtos.SystemConfigUpdateRequest;
import com.wanyue.common.dto.M09Dtos.SystemConfigUpsertItem;
import com.wanyue.common.dto.M09Dtos.TeacherIncomeStatsResponse;
import com.wanyue.common.dto.M09Dtos.TeacherIncomeTrendItem;
import com.wanyue.common.dto.M09Dtos.TeacherProfileRequest;
import com.wanyue.common.dto.M09Dtos.TeacherProfileResponse;
import com.wanyue.common.dto.M09Dtos.TeacherStudentsResponse;
import com.wanyue.common.dto.TeacherAuthDtos.AccessCheckResponse;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class M09Service {
    private static final int TREND_DAYS = 7;
    private static final String HOME_PROMO_BANNERS_KEY = "home.promo_banners";
    private final M09Repository m09Repository;
    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final ObjectMapper objectMapper;
    private final RefundService refundService;

    public M09Service(
            M09Repository m09Repository,
            UserRepository userRepository,
            AuditRepository auditRepository,
            ObjectMapper objectMapper,
            RefundService refundService
    ) {
        this.m09Repository = m09Repository;
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.objectMapper = objectMapper;
        this.refundService = refundService;
    }

    public TeacherStudentsResponse getTeacherStudents(long teacherId, String roleType, String keyword, int page, int pageSize) {
        requireApprovedTeacher(teacherId, roleType);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        String safeKeyword = trimToNull(keyword);
        return new TeacherStudentsResponse(
                m09Repository.findTeacherStudents(teacherId, safeKeyword, offset, safePageSize),
                m09Repository.countTeacherStudents(teacherId, safeKeyword),
                safePage,
                safePageSize
        );
    }

    public AccessCheckResponse teacherAccessCheck(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        if (RoleConstants.TEACHER.equals(user.roleType()) && user.teacherAuthStatus() == 2) {
            return new AccessCheckResponse(true, 2, user.roleType(), "讲师认证已通过，可以访问教师端");
        }
        String message = switch (user.teacherAuthStatus()) {
            case 1 -> "讲师认证审核中，暂不可访问教师端";
            case 3 -> "讲师认证未通过，请补充资料后重新提交";
            default -> "尚未完成讲师认证，请先提交申请";
        };
        return new AccessCheckResponse(false, user.teacherAuthStatus(), user.roleType(), message);
    }

    public TeacherIncomeStatsResponse getTeacherIncomeStats(long teacherId, String roleType) {
        requireApprovedTeacher(teacherId, roleType);
        return new TeacherIncomeStatsResponse(
                m09Repository.sumTeacherRevenue(teacherId, null),
                m09Repository.sumTeacherRevenue(teacherId, LocalDate.now().withDayOfMonth(1).atStartOfDay()),
                m09Repository.countTeacherPaidOrders(teacherId),
                m09Repository.countTeacherPaidStudents(teacherId),
                m09Repository.findTeacherIncomeByCourse(teacherId, 10),
                m09Repository.findTeacherRecentPaidOrders(teacherId, 10),
                mergeTeacherIncomeTrend(
                        m09Repository.findTeacherIncomeTrend(teacherId, TREND_DAYS - 1),
                        m09Repository.findPlatformUserRegistrationTrend(TREND_DAYS - 1)
                )
        );
    }

    public TeacherProfileResponse getTeacherProfile(long teacherId, String roleType) {
        UserRecord user = requireApprovedTeacher(teacherId, roleType);
        return m09Repository.findTeacherProfile(teacherId)
                .orElseGet(() -> new TeacherProfileResponse(
                        user.id(),
                        user.nickname(),
                        user.avatar(),
                        "",
                        "",
                        user.updatedAt()
                ));
    }

    @Transactional
    public TeacherProfileResponse updateTeacherProfile(long teacherId, String roleType, TeacherProfileRequest request) {
        TeacherProfileResponse before = getTeacherProfile(teacherId, roleType);
        m09Repository.upsertTeacherProfile(
                teacherId,
                request.displayName().trim(),
                trimToNull(request.avatarUrl()),
                trimToNull(request.intro()),
                trimToNull(request.tags())
        );
        TeacherProfileResponse after = m09Repository.findTeacherProfile(teacherId).orElseThrow();
        auditRepository.record(
                teacherId,
                "TEACHER_PROFILE_UPDATE",
                "TEACHER_PROFILE",
                String.valueOf(teacherId),
                safeJson(Map.of("displayName", before.displayName())),
                safeJson(Map.of("displayName", after.displayName())),
                RequestIdHolder.get()
        );
        return after;
    }

    public AdminUserPageResponse getAdminUsers(String roleType, String keyword, String targetRoleType, Integer status, int page, int pageSize) {
        ensureAdmin(roleType);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        String safeKeyword = trimToNull(keyword);
        String safeRoleType = trimToNull(targetRoleType);
        return new AdminUserPageResponse(
                m09Repository.findAdminUsers(safeKeyword, safeRoleType, status, offset, safePageSize),
                m09Repository.countAdminUsers(safeKeyword, safeRoleType, status),
                safePage,
                safePageSize
        );
    }

    @Transactional
    public AdminUserItem banUser(long operatorId, String roleType, long targetUserId, AdminUserBanRequest request) {
        ensureAdmin(roleType);
        if (operatorId == targetUserId && Boolean.TRUE.equals(request.banned())) {
            throw AppException.badRequest(ErrorCodes.ROLE_FORBIDDEN, "不能封禁当前登录管理员");
        }
        UserRecord before = userRepository.findById(targetUserId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        int nextStatus = Boolean.TRUE.equals(request.banned()) ? 0 : 1;
        m09Repository.updateUserStatus(targetUserId, nextStatus);
        auditRepository.record(
                operatorId,
                nextStatus == 0 ? "USER_BAN" : "USER_UNBAN",
                "USER",
                String.valueOf(targetUserId),
                safeJson(Map.of("status", before.status())),
                safeJson(adminUserStatusPayload(nextStatus, request.reason())),
                RequestIdHolder.get()
        );
        return m09Repository.findAdminUsers(null, null, null, 0, 1)
                .stream()
                .filter(item -> item.id() == targetUserId)
                .findFirst()
                .orElseGet(() -> toAdminUserItem(userRepository.findById(targetUserId).orElseThrow()));
    }

    public AdminOrderPageResponse getAdminOrders(String roleType, String keyword, Integer orderStatus, Integer refundAuditStatus, int page, int pageSize) {
        ensureAdmin(roleType);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        String safeKeyword = trimToNull(keyword);
        return new AdminOrderPageResponse(
                m09Repository.findAdminOrders(safeKeyword, orderStatus, refundAuditStatus, offset, safePageSize),
                m09Repository.countAdminOrders(safeKeyword, orderStatus, refundAuditStatus),
                safePage,
                safePageSize
        );
    }

    public void auditRefundApply(long operatorId, String roleType, long applyId, AdminRefundAuditRequest request) {
        ensureAdmin(roleType);
        refundService.auditRefundApply(operatorId, roleType, applyId, request);
    }

    public void reconcileRefundApply(long operatorId, String roleType, long applyId) {
        ensureAdmin(roleType);
        refundService.reconcileRefundApply(operatorId, roleType, applyId);
    }

    public SystemConfigResponse getSystemConfig(String roleType) {
        ensureAdmin(roleType);
        return new SystemConfigResponse(m09Repository.findSystemConfigs());
    }

    @Transactional
    public SystemConfigResponse updateSystemConfig(long operatorId, String roleType, SystemConfigUpdateRequest request) {
        ensureAdmin(roleType);
        for (SystemConfigUpsertItem item : request.items()) {
            m09Repository.upsertSystemConfig(
                    item.configKey().trim(),
                    item.configValue().trim(),
                    trimToNull(item.remark()),
                    operatorId
            );
        }
        auditRepository.record(
                operatorId,
                "SYSTEM_CONFIG_UPDATE",
                "SYSTEM_CONFIG",
                "batch",
                null,
                safeJson(Map.of("count", request.items().size())),
                RequestIdHolder.get()
        );
        return getSystemConfig(roleType);
    }

    public HomeBannerConfigResponse getHomeBannerConfig(String roleType) {
        ensureAdmin(roleType);
        return new HomeBannerConfigResponse(readHomeBannerConfig(false));
    }

    @Transactional
    public HomeBannerConfigResponse updateHomeBannerConfig(long operatorId, String roleType, HomeBannerUpdateRequest request) {
        ensureAdmin(roleType);
        List<HomeBannerItem> items = normalizeHomeBannerItems(request.items());
        m09Repository.upsertSystemConfig(
                HOME_PROMO_BANNERS_KEY,
                safeJson(items),
                "首页活动轮播配置",
                operatorId
        );
        auditRepository.record(
                operatorId,
                "HOME_BANNER_UPDATE",
                "SYSTEM_CONFIG",
                HOME_PROMO_BANNERS_KEY,
                null,
                safeJson(Map.of("count", items.size())),
                RequestIdHolder.get()
        );
        return new HomeBannerConfigResponse(items);
    }

    public List<HomeBannerItem> getEnabledHomeBanners() {
        return readHomeBannerConfig(true);
    }

    public AdminDashboardOverviewResponse getDashboardOverview(String roleType) {
        ensureAdmin(roleType);
        return m09Repository.getDashboardOverview();
    }

    private UserRecord requireApprovedTeacher(long userId, String roleType) {
        if (!RoleConstants.TEACHER.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅认证讲师可访问教师端");
        }
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        if (user.teacherAuthStatus() != 2) {
            throw AppException.forbidden(ErrorCodes.TEACHER_ACCESS_DENIED, "讲师认证通过后才能访问教师端");
        }
        return user;
    }

    private void ensureAdmin(String roleType) {
        if (!RoleConstants.ADMIN.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅管理员可执行此操作");
        }
    }

    private AdminUserItem toAdminUserItem(UserRecord user) {
        return new AdminUserItem(
                user.id(),
                user.mobile(),
                user.nickname(),
                user.avatar(),
                user.roleType(),
                user.teacherAuthStatus(),
                user.status(),
                user.lastLoginAt(),
                user.createdAt()
        );
    }

    private Map<String, Object> adminUserStatusPayload(int status, String reason) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("status", status);
        payload.put("reason", trimToNull(reason));
        return payload;
    }

    private List<TeacherIncomeTrendItem> mergeTeacherIncomeTrend(
            List<TeacherIncomeTrendItem> revenueTrend,
            List<TeacherIncomeTrendItem> newUserTrend
    ) {
        Map<String, TeacherIncomeTrendItem> merged = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        for (int offset = TREND_DAYS - 1; offset >= 0; offset--) {
            String date = today.minusDays(offset).toString();
            merged.put(date, new TeacherIncomeTrendItem(date, 0L, 0L, 0L));
        }
        for (TeacherIncomeTrendItem item : revenueTrend) {
            merged.put(item.date(), new TeacherIncomeTrendItem(
                    item.date(),
                    item.revenueCent(),
                    item.paidOrderCount(),
                    merged.getOrDefault(item.date(), new TeacherIncomeTrendItem(item.date(), 0L, 0L, 0L)).newUserCount()
            ));
        }
        for (TeacherIncomeTrendItem item : newUserTrend) {
            TeacherIncomeTrendItem current = merged.getOrDefault(item.date(), new TeacherIncomeTrendItem(item.date(), 0L, 0L, 0L));
            merged.put(item.date(), new TeacherIncomeTrendItem(
                    item.date(),
                    current.revenueCent(),
                    current.paidOrderCount(),
                    item.newUserCount()
            ));
        }
        return List.copyOf(merged.values());
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private List<HomeBannerItem> readHomeBannerConfig(boolean onlyEnabled) {
        return m09Repository.findSystemConfigByKey(HOME_PROMO_BANNERS_KEY)
                .map(item -> parseHomeBannerConfig(item.configValue(), onlyEnabled))
                .orElse(List.of());
    }

    private List<HomeBannerItem> parseHomeBannerConfig(String rawValue, boolean onlyEnabled) {
        if (rawValue == null || rawValue.isBlank()) {
            return List.of();
        }
        try {
            List<HomeBannerItem> parsed = objectMapper.readValue(rawValue, new TypeReference<List<HomeBannerItem>>() {
            });
            return parsed.stream()
                    .map(this::normalizeHomeBannerItem)
                    .filter(item -> !onlyEnabled || item.enabled())
                    .sorted(java.util.Comparator.comparingInt(HomeBannerItem::sort).thenComparing(HomeBannerItem::id))
                    .limit(10)
                    .toList();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<HomeBannerItem> normalizeHomeBannerItems(List<HomeBannerUpsertItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        return items.stream()
                .map(item -> normalizeHomeBannerItem(new HomeBannerItem(
                        item.id(),
                        item.imageUrl(),
                        item.theme(),
                        item.eyebrow(),
                        item.title(),
                        item.subtitle(),
                        item.chip(),
                        item.corner(),
                        item.linkType(),
                        item.linkValue(),
                        item.sort(),
                        Boolean.TRUE.equals(item.enabled())
                )))
                .sorted(java.util.Comparator.comparingInt(HomeBannerItem::sort).thenComparing(HomeBannerItem::id))
                .limit(10)
                .toList();
    }

    private HomeBannerItem normalizeHomeBannerItem(HomeBannerItem item) {
        String linkType = normalizeHomeBannerLinkType(item.linkType());
        String linkValue = trimToNull(item.linkValue());
        if (!"CUSTOM_PATH".equals(linkType)) {
            linkValue = null;
        }
        return new HomeBannerItem(
                trimToNull(item.id()) != null ? item.id().trim() : UUID.randomUUID().toString().replace("-", ""),
                normalizeRequiredText(item.imageUrl(), 500, "轮播图图片不能为空"),
                normalizeHomeBannerTheme(item.theme()),
                normalizeOptionalText(item.eyebrow(), 32),
                normalizeRequiredText(item.title(), 32, "轮播标题不能为空"),
                normalizeOptionalText(item.subtitle(), 120),
                normalizeOptionalText(item.chip(), 24),
                normalizeOptionalText(item.corner(), 16),
                linkType,
                linkValue,
                Math.max(item.sort(), 0),
                item.enabled()
        );
    }

    private String normalizeHomeBannerTheme(String value) {
        String safe = trimToNull(value);
        if ("rose".equalsIgnoreCase(safe)) {
            return "rose";
        }
        if ("blue".equalsIgnoreCase(safe)) {
            return "blue";
        }
        return "gold";
    }

    private String normalizeHomeBannerLinkType(String value) {
        String safe = trimToNull(value);
        if (safe == null) {
            return "NONE";
        }
        return switch (safe.toUpperCase()) {
            case "COURSE_LIST" -> "COURSE_LIST";
            case "LIVE_SQUARE" -> "LIVE_SQUARE";
            case "NEWS_LIST" -> "NEWS_LIST";
            case "CUSTOM_PATH" -> "CUSTOM_PATH";
            default -> "NONE";
        };
    }

    private String normalizeRequiredText(String value, int maxLength, String message) {
        String safe = trimToNull(value);
        if (safe == null) {
            throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, message);
        }
        if (safe.length() > maxLength) {
            throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, message);
        }
        return safe;
    }

    private String normalizeOptionalText(String value, int maxLength) {
        String safe = trimToNull(value);
        if (safe == null) {
            return null;
        }
        if (safe.length() > maxLength) {
            throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, "配置内容超出长度限制");
        }
        return safe;
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
