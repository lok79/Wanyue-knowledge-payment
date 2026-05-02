package com.wanyue.common.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.api.RoleConstants;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.CourseOverviewRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.InteractionRepository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.InteractionDtos;
import com.wanyue.common.dto.InteractionDtos.ActionResponse;
import com.wanyue.common.dto.InteractionDtos.AdminNewsUpsertRequest;
import com.wanyue.common.dto.InteractionDtos.FavoriteItem;
import com.wanyue.common.dto.InteractionDtos.FavoriteListResponse;
import com.wanyue.common.dto.InteractionDtos.FavoriteToggleRequest;
import com.wanyue.common.dto.InteractionDtos.FeedbackCreateRequest;
import com.wanyue.common.dto.InteractionDtos.FeedbackCreateResponse;
import com.wanyue.common.dto.InteractionDtos.FollowToggleRequest;
import com.wanyue.common.dto.InteractionDtos.MessageItem;
import com.wanyue.common.dto.InteractionDtos.MessageListResponse;
import com.wanyue.common.dto.InteractionDtos.MessageReadRequest;
import com.wanyue.common.dto.InteractionDtos.NewsDetailResponse;
import com.wanyue.common.dto.InteractionDtos.NewsItem;
import com.wanyue.common.dto.InteractionDtos.NewsListResponse;
import com.wanyue.common.dto.InteractionDtos.ReportAppealRequest;
import com.wanyue.common.dto.InteractionDtos.ReportCreateRequest;
import com.wanyue.common.dto.InteractionDtos.ReportCreateResponse;
import com.wanyue.common.dto.InteractionDtos.ReportItem;
import com.wanyue.common.dto.InteractionDtos.ReportListResponse;
import com.wanyue.common.dto.InteractionDtos.ReportProcessRequest;
import com.wanyue.common.dto.InteractionDtos.ToggleResponse;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class InteractionService {
    private final InteractionRepository interactionRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final ObjectMapper objectMapper;
    private final UserMessageService userMessageService;
    private final SensitiveWordFilterService sensitiveWordFilterService;

    public InteractionService(
            InteractionRepository interactionRepository,
            CourseRepository courseRepository,
            UserRepository userRepository,
            AuditRepository auditRepository,
            ObjectMapper objectMapper,
            UserMessageService userMessageService,
            SensitiveWordFilterService sensitiveWordFilterService
    ) {
        this.interactionRepository = interactionRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.objectMapper = objectMapper;
        this.userMessageService = userMessageService;
        this.sensitiveWordFilterService = sensitiveWordFilterService;
    }

    @Transactional
    public ToggleResponse toggleFavorite(long userId, FavoriteToggleRequest request) {
        requireActiveUser(userId);
        CourseOverviewRecord course = requirePublishedCourse(request.courseId());
        boolean active = interactionRepository.isFavoriteActive(userId, course.id());
        if (active) {
            interactionRepository.deactivateFavorite(userId, course.id());
        } else {
            interactionRepository.activateFavorite(userId, course.id());
            userMessageService.sendCourseMessage(userId, course.id(), "课程已收藏", "《" + course.title() + "》已加入你的收藏列表。");
        }
        auditRepository.record(
                userId,
                active ? "FAVORITE_CANCEL" : "FAVORITE_ADD",
                "COURSE",
                String.valueOf(course.id()),
                safeJson(Map.of("active", active)),
                safeJson(Map.of("active", !active)),
                RequestIdHolder.get()
        );
        return new ToggleResponse(!active);
    }

    public FavoriteListResponse getFavoriteList(long userId, int page, int pageSize) {
        requireActiveUser(userId);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        List<FavoriteItem> list = interactionRepository.findFavorites(userId, offset, safePageSize)
                .stream()
                .map(row -> new FavoriteItem(
                        row.id(),
                        row.courseId(),
                        row.title(),
                        row.coverUrl(),
                        row.teacherId(),
                        row.teacherName(),
                        row.priceCent(),
                        row.createdAt()
                ))
                .toList();
        return new FavoriteListResponse(list, interactionRepository.countFavorites(userId), safePage, safePageSize);
    }

    public ToggleResponse getFavoriteStatus(long userId, long courseId) {
        requireActiveUser(userId);
        requirePublishedCourse(courseId);
        return new ToggleResponse(interactionRepository.isFavoriteActive(userId, courseId));
    }

    @Transactional
    public ToggleResponse toggleFollow(long userId, FollowToggleRequest request) {
        UserRecord user = requireActiveUser(userId);
        UserRecord target = requireActiveUser(request.targetUserId());
        if (user.id() == target.id()) {
            throw AppException.badRequest(ErrorCodes.FOLLOW_TARGET_INVALID, "不能关注自己");
        }
        if (!RoleConstants.TEACHER.equals(target.roleType())) {
            throw AppException.badRequest(ErrorCodes.FOLLOW_TARGET_INVALID, "只能关注讲师");
        }
        boolean active = interactionRepository.isFollowActive(user.id(), target.id());
        if (active) {
            interactionRepository.deactivateFollow(user.id(), target.id());
        } else {
            interactionRepository.activateFollow(user.id(), target.id());
            userMessageService.sendTeacherMessage(user.id(), target.id(), "关注成功", "你已关注讲师 " + target.nickname() + "。");
        }
        auditRepository.record(
                userId,
                active ? "FOLLOW_CANCEL" : "FOLLOW_ADD",
                "USER",
                String.valueOf(target.id()),
                safeJson(Map.of("active", active)),
                safeJson(Map.of("active", !active)),
                RequestIdHolder.get()
        );
        return new ToggleResponse(!active);
    }

    public ToggleResponse getFollowStatus(long userId, long targetUserId) {
        UserRecord user = requireActiveUser(userId);
        UserRecord target = requireActiveUser(targetUserId);
        if (user.id() == target.id()) {
            return new ToggleResponse(false);
        }
        if (!RoleConstants.TEACHER.equals(target.roleType())) {
            return new ToggleResponse(false);
        }
        return new ToggleResponse(interactionRepository.isFollowActive(user.id(), target.id()));
    }

    public MessageListResponse getMessages(long userId, int page, int pageSize) {
        requireActiveUser(userId);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        List<MessageItem> list = interactionRepository.findMessages(userId, offset, safePageSize)
                .stream()
                .map(row -> new MessageItem(row.id(), row.bizType(), row.bizId(), row.title(), row.content(), row.read(), row.createdAt()))
                .toList();
        return new MessageListResponse(
                list,
                interactionRepository.countMessages(userId),
                interactionRepository.countUnreadMessages(userId),
                safePage,
                safePageSize
        );
    }

    @Transactional
    public ActionResponse readMessages(long userId, MessageReadRequest request) {
        requireActiveUser(userId);
        int updated = request.all()
                ? interactionRepository.markAllMessagesRead(userId)
                : interactionRepository.markMessagesRead(userId, request.messageIds());
        if (!request.all() && updated <= 0) {
            throw AppException.badRequest(ErrorCodes.MESSAGE_NOT_FOUND, "未找到可标记的消息");
        }
        return new ActionResponse(true);
    }

    public NewsListResponse getNewsList(String keyword, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        List<NewsItem> list = interactionRepository.findPublishedNews(trimToNull(keyword), offset, safePageSize)
                .stream()
                .map(row -> new NewsItem(row.id(), row.title(), row.summary(), row.coverUrl(), row.publishAt()))
                .toList();
        return new NewsListResponse(list, interactionRepository.countPublishedNews(trimToNull(keyword)), safePage, safePageSize);
    }

    public NewsDetailResponse getNewsDetail(long id) {
        return interactionRepository.findPublishedNewsById(id)
                .map(row -> new NewsDetailResponse(row.id(), row.title(), row.summary(), row.coverUrl(), row.contentHtml(), row.publishAt()))
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.NEWS_NOT_FOUND, "资讯不存在或未发布"));
    }

    @Transactional
    public FeedbackCreateResponse createFeedback(long userId, FeedbackCreateRequest request) {
        requireActiveUser(userId);
        String content = normalizeText(request.content(), 1000, "反馈内容不能为空");
        List<String> imageUrls = normalizeImageUrls(request.imageUrls());
        long id = interactionRepository.createFeedback(userId, content, safeJson(imageUrls));
        userMessageService.sendFeedbackMessage(userId, id, "反馈已提交", "你的反馈已进入处理队列，我们会尽快核实。");
        auditRepository.record(
                userId,
                "FEEDBACK_CREATE",
                "USER_FEEDBACK",
                String.valueOf(id),
                null,
                safeJson(Map.of("imageCount", imageUrls.size())),
                RequestIdHolder.get()
        );
        return interactionRepository.findFeedbackById(id)
                .map(row -> new FeedbackCreateResponse(row.id(), row.status(), row.createdAt()))
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.FEEDBACK_INVALID, "反馈提交失败"));
    }

    @Transactional
    public ReportCreateResponse createReport(long userId, ReportCreateRequest request) {
        UserRecord reporter = requireActiveUser(userId);
        String reportType = normalizeReportType(request.reportType());
        String reasonCode = normalizeRequiredText(request.reasonCode(), 32, "举报原因不能为空");
        String reasonText = normalizeRequiredText(request.reasonText(), 64, "举报原因文本不能为空");
        String content = normalizeText(request.content(), 1000, "举报内容不能为空");
        List<String> evidenceUrls = normalizeImageUrls(request.evidenceUrls());

        TargetSnapshot snapshot = prepareReportTarget(reportType, request.targetTeacherId(), request.targetCourseId());

        long id = interactionRepository.createReport(
                userId,
                reportType,
                snapshot.targetTeacherId(),
                snapshot.targetCourseId(),
                reasonCode,
                reasonText,
                content,
                safeJson(evidenceUrls),
                snapshot.targetTeacherName(),
                snapshot.targetCourseTitle(),
                reporter.nickname()
        );

        userMessageService.sendReportMessage(userId, id, "举报已提交", "你的投诉举报已进入处理队列，我们会尽快核实。");
        if (snapshot.targetTeacherId() > 0) {
            userMessageService.sendReportMessage(
                    snapshot.targetTeacherId(),
                    id,
                    "收到新的投诉举报",
                    reportType.equals("COURSE")
                            ? "你的一门课程收到新的投诉举报，请在教师端查看详情。"
                            : "你收到一条新的老师举报记录，请在教师端查看详情。"
            );
        }
        auditRepository.record(
                userId,
                "REPORT_CREATE",
                "USER_REPORT",
                String.valueOf(id),
                null,
                safeJson(mapOfNullable(
                        "reportType", reportType,
                        "targetTeacherId", snapshot.targetTeacherId(),
                        "targetCourseId", snapshot.targetCourseId(),
                        "reasonCode", reasonCode,
                        "evidenceCount", evidenceUrls.size()
                )),
                RequestIdHolder.get()
        );
        return interactionRepository.findReportById(id)
                .map(row -> new ReportCreateResponse(row.id(), row.status(), row.createdAt()))
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.REPORT_INVALID, "举报提交失败"));
    }

    public ReportListResponse getMyReports(long userId, int page, int pageSize) {
        requireActiveUser(userId);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        List<ReportItem> list = interactionRepository.findReportsByReporter(userId, offset, safePageSize)
                .stream()
                .map(this::toReportItem)
                .toList();
        return new ReportListResponse(list, interactionRepository.countReportsByReporter(userId), safePage, safePageSize);
    }

    public ReportItem getMyReportDetail(long userId, long id) {
        requireActiveUser(userId);
        InteractionRepository.ReportRow current = interactionRepository.findReportById(id)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.REPORT_NOT_FOUND, "举报记录不存在"));
        if (current.reporterUserId() != userId) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "你无权查看这条举报记录");
        }
        return toReportItem(current);
    }

    public ReportListResponse getTeacherReports(long teacherId, String roleType, String scope, int page, int pageSize) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        String safeScope = normalizeTeacherReportScope(scope);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 100);
        int offset = (safePage - 1) * safePageSize;
        List<ReportItem> list = interactionRepository.findTeacherReports(teacherId, safeScope, offset, safePageSize)
                .stream()
                .map(this::toReportItem)
                .toList();
        return new ReportListResponse(list, interactionRepository.countTeacherReports(teacherId, safeScope), safePage, safePageSize);
    }

    public ReportListResponse getAdminReports(String roleType, String reportType, Integer status, String keyword, int page, int pageSize) {
        ensureAdmin(roleType);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 100);
        int offset = (safePage - 1) * safePageSize;
        String safeReportType = reportType == null || reportType.isBlank() ? null : normalizeReportType(reportType);
        Integer safeStatus = status == null || status < 0 ? null : normalizeReportStatus(status);
        List<ReportItem> list = interactionRepository.findAdminReports(safeReportType, safeStatus, trimToNull(keyword), offset, safePageSize)
                .stream()
                .map(this::toReportItem)
                .toList();
        return new ReportListResponse(list, interactionRepository.countAdminReports(safeReportType, safeStatus, trimToNull(keyword)), safePage, safePageSize);
    }

    public ReportItem getAdminReportDetail(String roleType, long id) {
        ensureAdmin(roleType);
        return interactionRepository.findReportById(id)
                .map(this::toReportItem)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.REPORT_NOT_FOUND, "举报记录不存在"));
    }

    @Transactional
    public ReportItem submitTeacherReportAppeal(long teacherId, String roleType, long id, ReportAppealRequest request) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        InteractionRepository.ReportRow current = interactionRepository.findReportById(id)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.REPORT_NOT_FOUND, "举报记录不存在"));
        if (current.targetTeacherId() != teacherId) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "你无权申诉这条举报记录");
        }
        if (current.status() != 2 && current.status() != 3) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "仅已处理完成的举报记录支持申诉");
        }
        if (current.appealStatus() == 1) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "该举报记录已提交过申诉，不能重复申诉");
        }
        String content = normalizeRequiredText(request.content(), 1000, "申诉内容不能为空");
        List<String> evidenceUrls = normalizeImageUrls(request.evidenceUrls());
        int updated = interactionRepository.submitReportAppeal(id, content, safeJson(evidenceUrls));
        if (updated <= 0) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "该举报记录暂不支持再次申诉");
        }
        userMessageService.sendReportMessage(teacherId, id, "申诉已提交", "你的举报申诉已提交成功，平台会结合原举报记录继续复核。");
        userMessageService.sendReportMessage(current.reporterUserId(), id, "举报进入复核", "讲师已提交申诉，你的举报记录已重新进入平台复核流程。");
        auditRepository.record(
                teacherId,
                "REPORT_APPEAL",
                "USER_REPORT",
                String.valueOf(id),
                safeJson(mapOfNullable(
                        "appealStatus", current.appealStatus(),
                        "appealContent", current.appealContent()
                )),
                safeJson(mapOfNullable(
                        "status", 1,
                        "appealStatus", 1,
                        "appealContent", content,
                        "appealEvidenceCount", evidenceUrls.size()
                )),
                RequestIdHolder.get()
        );
        return interactionRepository.findReportById(id)
                .map(this::toReportItem)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.REPORT_NOT_FOUND, "举报记录不存在"));
    }

    @Transactional
    public ReportItem processReport(long operatorId, String roleType, long id, ReportProcessRequest request) {
        ensureAdmin(roleType);
        InteractionRepository.ReportRow current = interactionRepository.findReportById(id)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.REPORT_NOT_FOUND, "举报记录不存在"));

        if (current.status() == 2 || current.status() == 3) {
            throw AppException.badRequest(ErrorCodes.REPORT_ALREADY_PROCESSED, "该举报记录已完成处理");
        }

        int targetStatus = normalizeProcessStatus(request.status());
        String adminRemark = trimToNull(request.adminRemark());
        int updated = interactionRepository.processReport(id, targetStatus, adminRemark, operatorId);
        if (updated <= 0) {
            throw AppException.badRequest(ErrorCodes.REPORT_ALREADY_PROCESSED, "该举报记录已完成处理");
        }

        userMessageService.sendReportMessage(
                current.reporterUserId(),
                id,
                targetStatus == 1 ? "举报处理中" : "举报处理结果已更新",
                buildReporterResultMessage(targetStatus, adminRemark)
        );
        if (current.targetTeacherId() > 0) {
            userMessageService.sendReportMessage(
                    current.targetTeacherId(),
                    id,
                    targetStatus == 1 ? "投诉举报处理中" : "投诉举报处理完成",
                    buildTeacherResultMessage(current.reportType(), targetStatus, adminRemark)
            );
        }

        auditRepository.record(
                operatorId,
                "REPORT_PROCESS",
                "USER_REPORT",
                String.valueOf(id),
                safeJson(mapOfNullable("status", current.status(), "adminRemark", current.adminRemark())),
                safeJson(mapOfNullable("status", targetStatus, "adminRemark", adminRemark)),
                RequestIdHolder.get()
        );
        return interactionRepository.findReportById(id)
                .map(this::toReportItem)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.REPORT_NOT_FOUND, "举报记录不存在"));
    }

    public NewsListResponse getAdminNewsList(String roleType, int page, int pageSize) {
        ensureAdmin(roleType);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;
        List<NewsItem> list = interactionRepository.findAdminNews(offset, safePageSize)
                .stream()
                .map(row -> new NewsItem(row.id(), row.title(), row.summary(), row.coverUrl(), row.publishAt()))
                .toList();
        return new NewsListResponse(list, interactionRepository.countAdminNews(), safePage, safePageSize);
    }

    @Transactional
    public NewsDetailResponse createAdminNews(long operatorId, String roleType, AdminNewsUpsertRequest request) {
        ensureAdmin(roleType);
        PreparedNews prepared = prepareNews(request);
        long id = interactionRepository.createNews(prepared.title(), prepared.summary(), prepared.coverUrl(), prepared.contentHtml(), prepared.status(), prepared.publishAt());
        auditRepository.record(operatorId, "NEWS_CREATE", "NEWS_ARTICLE", String.valueOf(id), null, safeJson(Map.of("status", prepared.status())), RequestIdHolder.get());
        return getAdminNewsDetail(roleType, id);
    }

    @Transactional
    public NewsDetailResponse updateAdminNews(long operatorId, String roleType, long id, AdminNewsUpsertRequest request) {
        ensureAdmin(roleType);
        InteractionRepository.NewsRow current = interactionRepository.findNewsById(id)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.NEWS_NOT_FOUND, "资讯不存在"));
        PreparedNews prepared = prepareNews(request);
        interactionRepository.updateNews(id, prepared.title(), prepared.summary(), prepared.coverUrl(), prepared.contentHtml(), prepared.status(), prepared.publishAt());
        auditRepository.record(
                operatorId,
                "NEWS_UPDATE",
                "NEWS_ARTICLE",
                String.valueOf(id),
                safeJson(Map.of("status", current.status(), "title", current.title())),
                safeJson(Map.of("status", prepared.status(), "title", prepared.title())),
                RequestIdHolder.get()
        );
        return getAdminNewsDetail(roleType, id);
    }

    public NewsDetailResponse getAdminNewsDetail(String roleType, long id) {
        ensureAdmin(roleType);
        return interactionRepository.findNewsById(id)
                .map(row -> new NewsDetailResponse(row.id(), row.title(), row.summary(), row.coverUrl(), row.contentHtml(), row.publishAt()))
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.NEWS_NOT_FOUND, "资讯不存在"));
    }

    private CourseOverviewRecord requirePublishedCourse(long courseId) {
        return courseRepository.findPublishedById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在或尚未上架"));
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private ReportItem toReportItem(InteractionRepository.ReportRow row) {
        return new ReportItem(
                row.id(),
                row.reporterUserId(),
                row.reporterNicknameSnapshot(),
                row.reportType(),
                row.targetTeacherId(),
                row.targetCourseId(),
                row.targetTeacherNameSnapshot(),
                row.targetCourseTitleSnapshot(),
                row.reasonCode(),
                row.reasonText(),
                row.content(),
                parseStringList(row.evidenceUrls()),
                row.status(),
                row.adminRemark(),
                row.handledBy(),
                row.handledAt(),
                row.appealStatus(),
                row.appealContent(),
                parseStringList(row.appealEvidenceUrls()),
                row.appealSubmittedAt(),
                row.createdAt()
        );
    }

    private void ensureNoSensitiveWord(String content) {
        if (sensitiveWordFilterService.containsSensitiveWord(content)) {
            throw AppException.badRequest(ErrorCodes.COMMENT_SENSITIVE_WORD, "评论包含敏感词，请修改后再发布");
        }
    }

    private String normalizeReportType(String value) {
        String normalized = normalizeRequiredText(value, 20, "举报类型不能为空").toUpperCase();
        if (!List.of("COURSE", "TEACHER").contains(normalized)) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "举报类型不合法");
        }
        return normalized;
    }

    private String normalizeTeacherReportScope(String value) {
        String scope = value == null || value.isBlank() ? "SELF" : value.trim().toUpperCase();
        if (!List.of("SELF", "COURSE").contains(scope)) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "举报查看范围不合法");
        }
        return scope;
    }

    private int normalizeReportStatus(int value) {
        if (value < 0 || value > 3) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "举报状态不合法");
        }
        return value;
    }

    private int normalizeProcessStatus(int value) {
        if (value < 1 || value > 3) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "处理状态不合法");
        }
        return value;
    }

    private String normalizeRequiredText(String value, int maxLength, String blankMessage) {
        if (value == null || value.isBlank()) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, blankMessage);
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "字段长度超出限制");
        }
        return trimmed;
    }

    private TargetSnapshot prepareReportTarget(String reportType, long targetTeacherId, long targetCourseId) {
        if ("COURSE".equals(reportType)) {
            if (targetCourseId <= 0) {
                throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "投诉课程时必须选择课程");
            }
            CourseOverviewRecord course = courseRepository.findCourseById(targetCourseId)
                    .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在"));
            UserRecord teacher = requireActiveUser(course.teacherId());
            return new TargetSnapshot(teacher.id(), course.id(), teacher.nickname(), course.title());
        }

        if (targetTeacherId <= 0) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "举报老师时必须选择老师");
        }
        UserRecord teacher = requireActiveUser(targetTeacherId);
        if (!RoleConstants.TEACHER.equals(teacher.roleType())) {
            throw AppException.badRequest(ErrorCodes.REPORT_INVALID, "举报对象不是讲师");
        }
        return new TargetSnapshot(teacher.id(), null, teacher.nickname(), null);
    }

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<?> values = objectMapper.readValue(json, List.class);
            List<String> result = new ArrayList<>();
            for (Object value : values) {
                if (value instanceof String text && !text.isBlank()) {
                    result.add(text.trim());
                }
            }
            return result;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String buildReporterResultMessage(int status, String adminRemark) {
        if (status == 1) {
            return "你的投诉举报已进入人工处理阶段，请留意后续处理结果。";
        }
        String suffix = adminRemark == null || adminRemark.isBlank() ? "" : " 处理备注：" + adminRemark;
        return (status == 2 ? "你的投诉举报已核实成立。" : "你的投诉举报已核实，当前未判定成立。") + suffix;
    }

    private String buildTeacherResultMessage(String reportType, int status, String adminRemark) {
        if (status == 1) {
            return "与你相关的投诉举报正在处理中，请在教师端关注处理进展。";
        }
        String targetText = "COURSE".equals(reportType) ? "课程投诉" : "老师举报";
        String suffix = adminRemark == null || adminRemark.isBlank() ? "" : " 处理备注：" + adminRemark;
        return targetText + (status == 2 ? "已判定成立。" : "已处理完成。") + suffix;
    }

    private String normalizeText(String value, int maxLength, String blankMessage) {
        if (value == null || value.isBlank()) {
            throw AppException.badRequest(ErrorCodes.COMMENT_CONTENT_INVALID, blankMessage);
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw AppException.badRequest(ErrorCodes.COMMENT_CONTENT_INVALID, "内容长度超出限制");
        }
        return trimmed;
    }

    private List<String> normalizeImageUrls(List<String> value) {
        if (value == null || value.isEmpty()) {
            return List.of();
        }
        List<String> urls = value.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(String::trim)
                .distinct()
                .limit(6)
                .toList();
        for (String url : urls) {
            if (url.length() > 500 || !(url.startsWith("http://") || url.startsWith("https://"))) {
                throw AppException.badRequest(ErrorCodes.FEEDBACK_INVALID, "反馈图片地址不合法");
            }
        }
        return urls;
    }

    private PreparedNews prepareNews(AdminNewsUpsertRequest request) {
        int status = switch (request.status()) {
            case 1 -> 1;
            case 2 -> 2;
            default -> 0;
        };
        LocalDateTime publishAt = status == 1 ? LocalDateTime.now() : null;
        return new PreparedNews(
                request.title().trim(),
                trimToNull(request.summary()),
                trimToNull(request.coverUrl()),
                request.contentHtml().trim(),
                status,
                publishAt
        );
    }

    private void ensureAdmin(String roleType) {
        if (!RoleConstants.ADMIN.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅管理员可执行此操作");
        }
    }

    private void ensureTeacher(String roleType) {
        if (!RoleConstants.TEACHER.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅讲师可执行此操作");
        }
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private Map<String, Object> mapOfNullable(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int index = 0; index + 1 < pairs.length; index += 2) {
            Object key = pairs[index];
            if (key instanceof String textKey) {
                map.put(textKey, pairs[index + 1]);
            }
        }
        return map;
    }

    // ===== 课程评分 =====

    @Transactional
    public InteractionDtos.ReviewItem createReview(long userId, InteractionDtos.ReviewCreateRequest request) {
        requireActiveUser(userId);
        requirePublishedCourse(request.courseId());

        boolean bought = interactionRepository.hasUserBoughtCourse(userId, request.courseId());
        if (!bought) {
            throw AppException.forbidden(ErrorCodes.FORBIDDEN, "购买课程后才能评分");
        }

        var existing = interactionRepository.findReviewByUserAndCourse(userId, request.courseId());
        if (existing != null) {
            throw AppException.badRequest(ErrorCodes.CONFLICT, "你已经评价过该课程");
        }

        if (request.content() != null && !request.content().isBlank()) {
            ensureNoSensitiveWord(request.content());
        }

        long reviewId = interactionRepository.insertReview(userId, request.courseId(),
                0L, request.rating(), request.tags(), request.content());

        recalcCourseRating(request.courseId());

        return new InteractionDtos.ReviewItem(reviewId, userId, "", "",
                request.rating(), request.tags(), request.content(), java.time.LocalDateTime.now());
    }

    public InteractionDtos.MyReviewStatus getMyReviewStatus(long userId, long courseId) {
        var row = interactionRepository.findReviewByUserAndCourse(userId, courseId);
        if (row == null) {
            return new InteractionDtos.MyReviewStatus(false, null);
        }
        var item = new InteractionDtos.ReviewItem(
                row.id(), row.userId(), row.nickname(), row.avatar(),
                row.rating(), row.tags(), row.content(), row.createdAt());
        return new InteractionDtos.MyReviewStatus(true, item);
    }

    public InteractionDtos.ReviewListResponse getReviewList(long courseId, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 50);
        int offset = (safePage - 1) * safePageSize;

        var rows = interactionRepository.listReviewsByCourse(courseId, offset, safePageSize);
        var list = rows.stream().map(row -> new InteractionDtos.ReviewItem(
                row.id(), row.userId(), row.nickname(), row.avatar(),
                row.rating(), row.tags(), row.content(), row.createdAt()
        )).toList();

        long total = interactionRepository.countReviewsByCourse(courseId);
        var dist = interactionRepository.ratingDistribution(courseId);

        CourseOverviewRecord course = courseRepository.findCourseById(courseId).orElse(null);
        double avg = course != null ? course.avgRating() : 0;
        int cnt = course != null ? course.reviewCount() : 0;

        return new InteractionDtos.ReviewListResponse(list, total, safePage, safePageSize, avg, cnt, dist);
    }

    private void recalcCourseRating(long courseId) {
        var dist = interactionRepository.ratingDistribution(courseId);
        long total = dist.values().stream().mapToLong(Long::longValue).sum();
        if (total == 0) return;
        double weightedSum = 0;
        for (var entry : dist.entrySet()) {
            weightedSum += entry.getKey() * entry.getValue();
        }
        double avg = Math.round(weightedSum / total * 10.0) / 10.0;
        interactionRepository.updateCourseRatingSummary(courseId, avg, (int) total);
    }

    private record PreparedNews(String title, String summary, String coverUrl, String contentHtml, int status, LocalDateTime publishAt) {
    }

    private record TargetSnapshot(long targetTeacherId, Long targetCourseId, String targetTeacherName, String targetCourseTitle) {
    }
}
