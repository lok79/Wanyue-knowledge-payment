package com.wanyue.common.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.api.RoleConstants;
import com.wanyue.common.db.AdminCourseReviewRecord;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.auth.UserPrincipal;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.AuditRepository.AuditLogRow;
import com.wanyue.common.db.CourseCategoryRecord;
import com.wanyue.common.db.CourseDraftLessonRecord;
import com.wanyue.common.db.CourseDraftRecord;
import com.wanyue.common.db.CourseLessonAiAssetRecord;
import com.wanyue.common.db.CourseLessonAiAssetRepository;
import com.wanyue.common.db.CourseLessonRecord;
import com.wanyue.common.db.CourseOverviewRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.InteractionRepository;
import com.wanyue.common.db.LearnRepository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.CourseDtos.AdminCourseAuditRequest;
import com.wanyue.common.dto.CourseDtos.AdminCourseReviewItem;
import com.wanyue.common.dto.CourseDtos.AdminCourseReviewPageResponse;
import com.wanyue.common.dto.CourseDtos.AdminPendingCourseItem;
import com.wanyue.common.dto.CourseDtos.AdminPendingCoursePageResponse;
import com.wanyue.common.dto.CourseDtos.CategoryItem;
import com.wanyue.common.dto.CourseDtos.CourseCard;
import com.wanyue.common.dto.CourseDtos.CourseDetailResponse;
import com.wanyue.common.dto.CourseDtos.CourseLessonCatalogResponse;
import com.wanyue.common.dto.CourseDtos.CourseLessonItem;
import com.wanyue.common.dto.CourseDtos.CourseListResponse;
import com.wanyue.common.dto.CourseDtos.HomeResponse;
import com.wanyue.common.dto.CourseDtos.TeacherCourseDetailResponse;
import com.wanyue.common.dto.CourseDtos.TeacherCourseOffShelfRequest;
import com.wanyue.common.dto.CourseDtos.TeacherCoursePageResponse;
import com.wanyue.common.dto.CourseDtos.TeacherCourseSummary;
import com.wanyue.common.dto.CourseDtos.TeacherCourseUpsertRequest;
import com.wanyue.common.dto.CourseDtos.TeacherLessonUpsertRequest;
import com.wanyue.common.dto.CourseDtos.TeacherLessonVideoUploadResponse;
import com.wanyue.common.dto.LearnDtos.LessonPlayAuthResponse;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CourseService {
    private static final int COURSE_STATUS_REJECTED = -1;
    private static final int COURSE_STATUS_PENDING = 0;
    private static final int COURSE_STATUS_DRAFT = 1;
    private static final int COURSE_STATUS_PUBLISHED = 2;
    private static final int SALE_STATUS_ON_SALE = 1;
    private static final int SALE_STATUS_STOP_SALE = 2;
    private static final int OFF_SHELF_STATUS_NONE = 0;
    private static final int OFF_SHELF_STATUS_PENDING = 1;
    private static final int OFF_SHELF_STATUS_REJECTED = 2;
    private static final int COURSE_DRAFT_STATUS_REJECTED = -1;
    private static final int COURSE_DRAFT_STATUS_PENDING = 0;
    private static final int COURSE_DRAFT_STATUS_EDITING = 1;

    private final CourseRepository courseRepository;
    private final InteractionRepository interactionRepository;
    private final CourseCategoryCacheService categoryCacheService;
    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final LearnRepository learnRepository;
    private final CourseLessonAiAssetRepository courseLessonAiAssetRepository;
    private final ObjectMapper objectMapper;
    private final AliyunVodService aliyunVodService;
    private final M09Service m09Service;

    public CourseService(
            CourseRepository courseRepository,
            InteractionRepository interactionRepository,
            CourseCategoryCacheService categoryCacheService,
            UserRepository userRepository,
            AuditRepository auditRepository,
            LearnRepository learnRepository,
            CourseLessonAiAssetRepository courseLessonAiAssetRepository,
            ObjectMapper objectMapper,
            AliyunVodService aliyunVodService,
            M09Service m09Service
    ) {
        this.courseRepository = courseRepository;
        this.interactionRepository = interactionRepository;
        this.categoryCacheService = categoryCacheService;
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.learnRepository = learnRepository;
        this.courseLessonAiAssetRepository = courseLessonAiAssetRepository;
        this.objectMapper = objectMapper;
        this.aliyunVodService = aliyunVodService;
        this.m09Service = m09Service;
    }

    public HomeResponse getHome() {
        List<CategoryItem> categories = categoryCacheService.getActiveCategories().stream()
                .map(this::toCategoryItem)
                .toList();
        return new HomeResponse(
                categories,
                m09Service.getEnabledHomeBanners(),
                courseRepository.findHomeHotCourses(6).stream().map(this::toCourseCard).toList(),
                courseRepository.findHomeNewestCourses(8).stream().map(this::toCourseCard).toList()
        );
    }

    public CourseListResponse getPublishedList(Long categoryId, String contentType, String keyword, String sort, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 20);
        int offset = (safePage - 1) * safePageSize;
        if (categoryId != null && categoryId > 0) {
            requireActiveCategory(categoryId);
        }
        String safeContentType = normalizeContentType(contentType);
        List<CourseCard> list = courseRepository.findPublishedCourses(categoryId, safeContentType, trimToNull(keyword), sort, offset, safePageSize)
                .stream()
                .map(this::toCourseCard)
                .toList();
        return new CourseListResponse(
                list,
                courseRepository.countPublishedCourses(categoryId, safeContentType, trimToNull(keyword), sort),
                safePage,
                safePageSize
        );
    }

    public CourseDetailResponse getPublishedDetail(long courseId) {
        CourseOverviewRecord course = requirePublishedCourse(courseId);
        CourseLessonCatalogResponse catalog = buildPublicLessonCatalog(course);
        return new CourseDetailResponse(
                course.id(),
                course.teacherId(),
                course.title(),
                course.coverUrl(),
                course.courseType(),
                course.contentForm(),
                course.priceCent(),
                course.payType(),
                course.trialEnabled(),
                course.hot(),
                course.buyCount(),
                course.avgRating(),
                course.reviewCount(),
                course.lessonCount(),
                catalog.previewLessonCount(),
                catalog.owned(),
                isFavorite(course),
                isFollowing(course),
                course.teacherName(),
                course.categoryName(),
                course.publishAt()
        );
    }

    public CourseListResponse getPublishedTeacherCourses(long teacherId, Long excludeCourseId, int page, int pageSize) {
        requireActiveUser(teacherId);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 12);
        int offset = (safePage - 1) * safePageSize;
        List<CourseCard> list = courseRepository.findPublishedCoursesByTeacher(teacherId, excludeCourseId, offset, safePageSize)
                .stream()
                .map(this::toCourseCard)
                .toList();
        return new CourseListResponse(
                list,
                courseRepository.countPublishedCoursesByTeacher(teacherId, excludeCourseId),
                safePage,
                safePageSize
        );
    }

    public CourseLessonCatalogResponse getPublishedLessons(long courseId) {
        CourseOverviewRecord course = requirePublishedCourse(courseId);
        return buildPublicLessonCatalog(course);
    }

    public CourseLessonCatalogResponse getPublishedTrialLessons(long courseId) {
        CourseOverviewRecord course = requirePublishedCourse(courseId);
        return buildTrialLessonCatalog(course);
    }

    public LessonPlayAuthResponse getPublishedTrialLessonPlayAuth(long lessonId) {
        CourseLessonRecord lesson = courseRepository.findActiveLessonById(lessonId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在或未启用"));
        CourseOverviewRecord course = requirePublishedCourse(lesson.courseId());
        if (!course.trialEnabled() || !lesson.isTrial()) {
            throw AppException.forbidden(ErrorCodes.LEARN_ACCESS_DENIED, "当前课时未开放试看");
        }
        if (!"VIDEO".equalsIgnoreCase(lesson.lessonType())) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "当前试看课时不是视频课时，无法获取播放凭证");
        }
        if (lesson.vodVideoId() == null || lesson.vodVideoId().isBlank()) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "当前试看课时未配置阿里云 VOD 视频");
        }
        CourseLessonAiAssetRecord aiAsset = courseLessonAiAssetRepository.findByLessonId(lesson.id()).orElse(null);
        return new LessonPlayAuthResponse(
                lesson.id(),
                lesson.vodVideoId(),
                aliyunVodService.getVideoPlayAuth(lesson.vodVideoId()),
                aliyunVodService.getVideoPlayUrl(lesson.vodVideoId()),
                aiAsset == null ? null : aiAsset.subtitleSrtUrl(),
                aiAsset == null ? null : aiAsset.subtitleVttUrl()
        );
    }

    public TeacherCoursePageResponse getTeacherCoursePage(long teacherId, String roleType, String keyword, Integer status, int page, int pageSize) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 20);
        int offset = (safePage - 1) * safePageSize;
        List<TeacherCourseSummary> list = courseRepository.findTeacherCourses(teacherId, trimToNull(keyword), status, offset, safePageSize)
                .stream()
                .map(course -> toTeacherCourseSummary(course, findDraftOrNull(course.id())))
                .toList();
        return new TeacherCoursePageResponse(
                list,
                courseRepository.countTeacherCourses(teacherId, trimToNull(keyword), status),
                safePage,
                safePageSize
        );
    }

    public TeacherCourseDetailResponse getTeacherCourseDetail(long teacherId, String roleType, long courseId) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        CourseOverviewRecord course = requireTeacherOwnedCourse(teacherId, courseId);
        return toTeacherCourseDetail(course, findDraftOrNull(course.id()));
    }

    public TeacherCourseDetailResponse getAdminPendingCourseDetail(String roleType, long courseId) {
        ensureAdmin(roleType);
        CourseOverviewRecord course = requireAdminAuditableCourse(courseId);
        return toTeacherCourseDetail(course, findDraftOrNull(course.id()));
    }

    public TeacherCourseDetailResponse getAdminCourseDetail(String roleType, long courseId) {
        ensureAdmin(roleType);
        CourseOverviewRecord course = courseRepository.findCourseById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在"));
        return toTeacherCourseDetail(course, findDraftOrNull(course.id()));
    }

    public LessonPlayAuthResponse getAdminLessonPlayAuth(String roleType, long courseId, long lessonId) {
        ensureAdmin(roleType);
        CourseOverviewRecord course = courseRepository.findCourseById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在"));
        CourseDraftRecord draft = findDraftOrNull(courseId);
        String vodVideoId;
        long resolvedLessonId = lessonId;
        if (isDraftVisible(course, draft)) {
            CourseDraftLessonRecord lesson = courseRepository.findDraftLessonById(draft.id(), lessonId)
                    .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在"));
            vodVideoId = lesson.vodVideoId();
            resolvedLessonId = lesson.id();
        } else {
            CourseLessonRecord lesson = courseRepository.findLessonById(courseId, lessonId)
                    .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在"));
            vodVideoId = lesson.vodVideoId();
        }
        if (vodVideoId == null || vodVideoId.isBlank()) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "当前课时未配置阿里云 VOD 视频");
        }
        CourseLessonAiAssetRecord aiAsset = courseLessonAiAssetRepository.findByLessonId(resolvedLessonId).orElse(null);
        return new LessonPlayAuthResponse(
                resolvedLessonId,
                vodVideoId,
                aliyunVodService.getVideoPlayAuth(vodVideoId),
                aliyunVodService.getVideoPlayUrl(vodVideoId),
                aiAsset == null ? null : aiAsset.subtitleSrtUrl(),
                aiAsset == null ? null : aiAsset.subtitleVttUrl()
        );
    }

    @Transactional
    public TeacherCourseDetailResponse createCourse(long teacherId, String roleType, TeacherCourseUpsertRequest request) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        CourseCategoryRecord category = requireActiveCategory(request.categoryId());
        long courseId = courseRepository.createCourse(
                teacherId,
                category.id(),
                request.title().trim(),
                request.coverUrl().trim(),
                request.courseType().trim(),
                request.contentForm().trim(),
                request.priceCent(),
                request.payType().trim(),
                request.trialEnabled(),
                request.hot()
        );
        auditRepository.record(
                teacherId,
                "COURSE_CREATE",
                "COURSE",
                String.valueOf(courseId),
                null,
                safeJson(Map.of("title", request.title().trim(), "categoryId", category.id())),
                RequestIdHolder.get()
        );
        return getTeacherCourseDetail(teacherId, roleType, courseId);
    }

    @Transactional
    public TeacherCourseDetailResponse updateCourse(long teacherId, String roleType, long courseId, TeacherCourseUpsertRequest request) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        CourseOverviewRecord course = requireTeacherOwnedCourse(teacherId, courseId);
        CourseDraftRecord draft = findDraftOrNull(courseId);
        CourseCategoryRecord category = requireActiveCategory(request.categoryId());
        if (isDraftVisible(course, draft)) {
            ensureDraftEditable(draft);
            courseRepository.updateCourseDraft(
                    draft.id(),
                    category.id(),
                    request.title().trim(),
                    request.coverUrl().trim(),
                    request.courseType().trim(),
                    request.contentForm().trim(),
                    request.priceCent(),
                    request.payType().trim(),
                    request.trialEnabled(),
                    request.hot()
            );
        } else {
            ensureEditable(course);
            courseRepository.updateCourse(
                    courseId,
                    category.id(),
                    request.title().trim(),
                    request.coverUrl().trim(),
                    request.courseType().trim(),
                    request.contentForm().trim(),
                    request.priceCent(),
                    request.payType().trim(),
                    request.trialEnabled(),
                    request.hot()
            );
        }
        auditRepository.record(
                teacherId,
                "COURSE_UPDATE",
                "COURSE",
                String.valueOf(courseId),
                safeJson(buildCourseUpdateBeforeState(course, draft)),
                safeJson(buildCourseUpdateAfterState(request, category, course, draft)),
                RequestIdHolder.get()
        );
        return getTeacherCourseDetail(teacherId, roleType, courseId);
    }

    @Transactional
    public TeacherCourseDetailResponse submitAudit(long teacherId, String roleType, long courseId) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        CourseOverviewRecord course = requireTeacherOwnedCourse(teacherId, courseId);
        CourseDraftRecord draft = findDraftOrNull(courseId);
        Map<String, Object> afterState = new LinkedHashMap<>();
        String action;
        if (isDraftVisible(course, draft)) {
            ensureDraftEditable(draft);
            List<CourseDraftLessonRecord> activeLessons = courseRepository.findDraftLessonsByDraftId(draft.id()).stream()
                    .filter(item -> item.status() == 1)
                    .toList();
            validateSubmitAudit(activeLessons, isFreeCourseDraft(draft), draft.trialEnabled());
            courseRepository.updateCourseDraftStatus(draft.id(), COURSE_DRAFT_STATUS_PENDING, null);
            action = "COURSE_RESHELF_SUBMIT_AUDIT";
            afterState.put("draftStatus", COURSE_DRAFT_STATUS_PENDING);
            afterState.put("workflowStatus", workflowStatus(course, findDraftOrNull(courseId)));
        } else {
            ensureEditable(course);
            List<CourseLessonRecord> activeLessons = courseRepository.findLessonsByCourseId(courseId).stream()
                    .filter(item -> item.status() == 1)
                    .toList();
            validateSubmitAudit(activeLessons, isFreeCourse(course), course.trialEnabled());
            DeletedLearnedLessonWarning warning = resolveDeletedLearnedLessonWarning(courseId);
            courseRepository.updateCourseStatus(courseId, COURSE_STATUS_PENDING, null, null);
            action = "COURSE_SUBMIT_AUDIT";
            afterState.put("status", COURSE_STATUS_PENDING);
            afterState.put("hasDeletedLearnedLessons", warning.hasDeletedLearnedLessons());
            afterState.put("deletedLearnedLessonTitles", warning.deletedLearnedLessonTitles());
        }
        auditRepository.record(
                teacherId,
                action,
                "COURSE",
                String.valueOf(courseId),
                safeJson(Map.of("status", course.status(), "saleStatus", course.saleStatus())),
                safeJson(afterState),
                RequestIdHolder.get()
        );
        return getTeacherCourseDetail(teacherId, roleType, courseId);
    }

    @Transactional
    public TeacherCourseDetailResponse submitOffShelf(long teacherId, String roleType, long courseId, TeacherCourseOffShelfRequest request) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        CourseOverviewRecord course = requireTeacherOwnedCourse(teacherId, courseId);
        if (course.status() != COURSE_STATUS_PUBLISHED || course.saleStatus() != SALE_STATUS_ON_SALE) {
            throw AppException.badRequest(ErrorCodes.COURSE_STATUS_INVALID, "仅上架售卖中的课程可申请停售");
        }
        if (course.offShelfStatus() == OFF_SHELF_STATUS_PENDING) {
            throw AppException.badRequest(ErrorCodes.COURSE_STATUS_INVALID, "当前课程已有待审核的停售申请");
        }
        if (findDraftOrNull(courseId) != null) {
            throw AppException.badRequest(ErrorCodes.COURSE_STATUS_INVALID, "当前课程已存在编辑版，请直接完善后重新提交上架审核");
        }
        String reason = request == null ? null : trimToNull(request.reason());
        LocalDateTime applyAt = LocalDateTime.now();
        courseRepository.updateCourseOffShelf(courseId, OFF_SHELF_STATUS_PENDING, reason, null, applyAt);
        Map<String, Object> afterState = new LinkedHashMap<>();
        afterState.put("status", course.status());
        afterState.put("saleStatus", course.saleStatus());
        afterState.put("offShelfStatus", OFF_SHELF_STATUS_PENDING);
        afterState.put("reason", reason);
        auditRepository.record(
                teacherId,
                "COURSE_SUBMIT_STOP_SALE",
                "COURSE",
                String.valueOf(courseId),
                safeJson(Map.of("status", course.status(), "offShelfStatus", course.offShelfStatus())),
                safeJson(afterState),
                RequestIdHolder.get()
        );
        return getTeacherCourseDetail(teacherId, roleType, courseId);
    }

    @Transactional
    public TeacherCourseDetailResponse createLesson(long teacherId, String roleType, long courseId, TeacherLessonUpsertRequest request) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        CourseOverviewRecord course = requireTeacherOwnedCourse(teacherId, courseId);
        CourseDraftRecord draft = findDraftOrNull(courseId);
        PreparedLessonPayload payload = prepareLessonPayload(request);
        long lessonId;
        if (isDraftVisible(course, draft)) {
            ensureDraftEditable(draft);
            lessonId = courseRepository.createDraftLesson(
                    draft.id(),
                    payload.lessonType(),
                    payload.title(),
                    payload.mediaUrl(),
                    payload.vodVideoId(),
                    payload.contentHtml(),
                    payload.externalPlatform(),
                    payload.externalRef(),
                    payload.externalUrl(),
                    payload.durationSec(),
                    payload.sort(),
                    payload.status(),
                    payload.isTrial()
            );
        } else {
            ensureEditable(course);
            lessonId = courseRepository.createLesson(
                    courseId,
                    payload.lessonType(),
                    payload.title(),
                    payload.mediaUrl(),
                    payload.vodVideoId(),
                    payload.contentHtml(),
                    payload.externalPlatform(),
                    payload.externalRef(),
                    payload.externalUrl(),
                    payload.durationSec(),
                    payload.sort(),
                    payload.status(),
                    payload.isTrial()
            );
        }
        auditRepository.record(
                teacherId,
                "COURSE_LESSON_CREATE",
                "COURSE_LESSON",
                String.valueOf(lessonId),
                null,
                safeJson(Map.of("courseId", courseId, "title", payload.title(), "lessonType", payload.lessonType(), "courseStatus", course.status())),
                RequestIdHolder.get()
        );
        return getTeacherCourseDetail(teacherId, roleType, courseId);
    }

    public TeacherLessonVideoUploadResponse uploadLessonVideo(long teacherId, String roleType, long courseId, MultipartFile file, String lessonTitle) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        CourseOverviewRecord course = requireTeacherOwnedCourse(teacherId, courseId);
        CourseDraftRecord draft = findDraftOrNull(courseId);
        if (isDraftVisible(course, draft)) {
            ensureDraftEditable(draft);
        } else {
            ensureEditable(course);
        }
        if (file == null || file.isEmpty()) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "请先选择要上传的视频文件");
        }
        String originalFilename = trimToNull(file.getOriginalFilename());
        if (originalFilename == null) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "视频文件名不能为空");
        }
        String contentType = trimToNull(file.getContentType());
        if (contentType != null && !contentType.startsWith("video/")) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "仅支持上传视频文件");
        }
        try (var inputStream = file.getInputStream()) {
            AliyunVodService.VideoUploadResult result = aliyunVodService.uploadVideo(
                    trimToNull(lessonTitle),
                    originalFilename,
                    contentType,
                    file.getSize(),
                    inputStream
            );
            auditRepository.record(
                    teacherId,
                    "COURSE_LESSON_VIDEO_UPLOAD",
                    "COURSE",
                    String.valueOf(courseId),
                    null,
                    safeJson(Map.of("courseId", courseId, "videoId", result.videoId(), "fileName", result.fileName(), "title", result.title())),
                    RequestIdHolder.get()
            );
            return new TeacherLessonVideoUploadResponse(result.videoId(), result.fileName(), result.title());
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                    "上传课时视频失败：" + ex.getMessage(),
                    ex
            );
        }
    }

    @Transactional
    public TeacherCourseDetailResponse updateLesson(long teacherId, String roleType, long courseId, long lessonId, TeacherLessonUpsertRequest request) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        CourseOverviewRecord course = requireTeacherOwnedCourse(teacherId, courseId);
        CourseDraftRecord draft = findDraftOrNull(courseId);
        PreparedLessonPayload payload = prepareLessonPayload(request);
        String beforeTitle;
        int beforeStatus;
        if (isDraftVisible(course, draft)) {
            ensureDraftEditable(draft);
            CourseDraftLessonRecord lesson = courseRepository.findDraftLessonById(draft.id(), lessonId)
                    .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在"));
            beforeTitle = lesson.title();
            beforeStatus = lesson.status();
            courseRepository.updateDraftLesson(
                    lessonId,
                    payload.lessonType(),
                    payload.title(),
                    payload.mediaUrl(),
                    payload.vodVideoId(),
                    payload.contentHtml(),
                    payload.externalPlatform(),
                    payload.externalRef(),
                    payload.externalUrl(),
                    payload.durationSec(),
                    payload.sort(),
                    payload.status(),
                    payload.isTrial()
            );
        } else {
            ensureEditable(course);
            CourseLessonRecord lesson = courseRepository.findLessonById(courseId, lessonId)
                    .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在"));
            beforeTitle = lesson.title();
            beforeStatus = lesson.status();
            courseRepository.updateLesson(
                    lessonId,
                    payload.lessonType(),
                    payload.title(),
                    payload.mediaUrl(),
                    payload.vodVideoId(),
                    payload.contentHtml(),
                    payload.externalPlatform(),
                    payload.externalRef(),
                    payload.externalUrl(),
                    payload.durationSec(),
                    payload.sort(),
                    payload.status(),
                    payload.isTrial()
            );
        }
        auditRepository.record(
                teacherId,
                "COURSE_LESSON_UPDATE",
                "COURSE_LESSON",
                String.valueOf(lessonId),
                safeJson(Map.of("title", beforeTitle, "status", beforeStatus)),
                safeJson(Map.of("title", payload.title(), "status", payload.status(), "lessonType", payload.lessonType(), "courseStatus", course.status())),
                RequestIdHolder.get()
        );
        return getTeacherCourseDetail(teacherId, roleType, courseId);
    }

    @Transactional
    public TeacherCourseDetailResponse deleteLesson(long teacherId, String roleType, long courseId, long lessonId) {
        ensureTeacher(roleType);
        requireActiveUser(teacherId);
        CourseOverviewRecord course = requireTeacherOwnedCourse(teacherId, courseId);
        CourseDraftRecord draft = findDraftOrNull(courseId);
        String lessonTitle;
        int lessonStatus;
        boolean hasLearningRecord;
        if (isDraftVisible(course, draft)) {
            ensureDraftEditable(draft);
            CourseDraftLessonRecord lesson = courseRepository.findDraftLessonById(draft.id(), lessonId)
                    .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在"));
            lessonTitle = lesson.title();
            lessonStatus = lesson.status();
            hasLearningRecord = false;
            courseRepository.deleteDraftLesson(lessonId);
        } else {
            ensureEditable(course);
            CourseLessonRecord lesson = courseRepository.findLessonById(courseId, lessonId)
                    .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在"));
            lessonTitle = lesson.title();
            lessonStatus = lesson.status();
            hasLearningRecord = learnRepository.existsLessonProgress(lessonId);
            courseRepository.deleteLesson(lessonId);
        }
        Map<String, Object> beforeState = new LinkedHashMap<>();
        beforeState.put("title", lessonTitle);
        beforeState.put("status", lessonStatus);
        beforeState.put("hasLearningRecord", hasLearningRecord);
        Map<String, Object> afterState = new LinkedHashMap<>();
        afterState.put("deleted", true);
        afterState.put("courseId", courseId);
        afterState.put("courseStatus", course.status());
        afterState.put("title", lessonTitle);
        afterState.put("hasLearningRecord", hasLearningRecord);
        auditRepository.record(
                teacherId,
                "COURSE_LESSON_DELETE",
                "COURSE_LESSON",
                String.valueOf(lessonId),
                safeJson(beforeState),
                safeJson(afterState),
                RequestIdHolder.get()
        );
        return getTeacherCourseDetail(teacherId, roleType, courseId);
    }

    public AdminPendingCoursePageResponse getPendingCourses(String roleType, int page, int pageSize) {
        ensureAdmin(roleType);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 20);
        int offset = (safePage - 1) * safePageSize;
        List<AdminPendingCourseItem> list = courseRepository.findPendingCourses(offset, safePageSize).stream()
                .map(course -> toAdminPendingCourseItem(course, findDraftOrNull(course.id())))
                .toList();
        return new AdminPendingCoursePageResponse(
                list,
                courseRepository.countPendingCourses(),
                safePage,
                safePageSize
        );
    }

    public AdminCourseReviewPageResponse getAdminCourseReviews(String roleType, int page, int pageSize) {
        ensureAdmin(roleType);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 100);
        List<AdminCourseReviewItem> list = buildAdminCourseReviews();
        int fromIndex = Math.min((safePage - 1) * safePageSize, list.size());
        int toIndex = Math.min(fromIndex + safePageSize, list.size());
        return new AdminCourseReviewPageResponse(
                list.subList(fromIndex, toIndex),
                list.size(),
                safePage,
                safePageSize
        );
    }

    @Transactional
    public TeacherCourseDetailResponse auditCourse(long operatorId, String roleType, long courseId, AdminCourseAuditRequest request) {
        ensureAdmin(roleType);
        CourseOverviewRecord course = requireAdminAuditableCourse(courseId);
        CourseDraftRecord draft = findDraftOrNull(courseId);
        String action = request.action().trim();
        String remark = trimToNull(request.remark());
        if (!"PASS".equals(action) && !"REJECT".equals(action)) {
            throw AppException.badRequest(ErrorCodes.COURSE_INVALID_ACTION, "审核动作不合法");
        }

        Map<String, Object> beforeState = new LinkedHashMap<>();
        beforeState.put("status", course.status());
        beforeState.put("saleStatus", course.saleStatus());
        beforeState.put("remark", course.auditRemark());
        beforeState.put("offShelfStatus", course.offShelfStatus());
        beforeState.put("offShelfReason", course.offShelfReason());
        beforeState.put("offShelfAuditRemark", course.offShelfAuditRemark());
        beforeState.put("draftStatus", draft == null ? null : draft.status());
        Map<String, Object> afterState = new LinkedHashMap<>();

        if (draft != null && course.saleStatus() == SALE_STATUS_STOP_SALE && draft.status() == COURSE_DRAFT_STATUS_PENDING) {
            if ("PASS".equals(action)) {
                publishDraftToCourse(course, draft);
                afterState.put("status", COURSE_STATUS_PUBLISHED);
                afterState.put("saleStatus", SALE_STATUS_ON_SALE);
                afterState.put("currentVersionNo", draft.targetVersionNo());
                afterState.put("draftDeleted", true);
            } else {
                if (remark == null) {
                    throw AppException.badRequest(ErrorCodes.COURSE_INVALID_ACTION, "驳回时必须填写原因");
                }
                courseRepository.updateCourseDraftStatus(draft.id(), COURSE_DRAFT_STATUS_REJECTED, remark);
                afterState.put("status", COURSE_STATUS_PUBLISHED);
                afterState.put("saleStatus", SALE_STATUS_STOP_SALE);
                afterState.put("draftStatus", COURSE_DRAFT_STATUS_REJECTED);
                afterState.put("draftAuditRemark", remark);
            }
            auditRepository.record(
                    operatorId,
                    "COURSE_RESHELF_AUDIT_" + action,
                    "COURSE",
                    String.valueOf(courseId),
                    safeJson(beforeState),
                    safeJson(afterState),
                    RequestIdHolder.get()
            );
            return getTeacherCourseDetail(course.teacherId(), RoleConstants.TEACHER, courseId);
        }

        if (course.status() == COURSE_STATUS_PENDING) {
            int nextStatus;
            LocalDateTime publishAt = null;
            if ("PASS".equals(action)) {
                nextStatus = COURSE_STATUS_PUBLISHED;
                publishAt = LocalDateTime.now();
            } else {
                if (remark == null) {
                    throw AppException.badRequest(ErrorCodes.COURSE_INVALID_ACTION, "驳回时必须填写原因");
                }
                nextStatus = COURSE_STATUS_REJECTED;
            }
            courseRepository.updateCourseStatus(courseId, nextStatus, remark, publishAt);
            afterState.put("status", nextStatus);
            afterState.put("saleStatus", course.saleStatus());
            afterState.put("remark", remark);
            afterState.put("offShelfStatus", course.offShelfStatus());
        } else {
            if ("PASS".equals(action)) {
                courseRepository.updateCourseSaleStatus(courseId, SALE_STATUS_STOP_SALE);
                courseRepository.updateCourseOffShelf(courseId, OFF_SHELF_STATUS_NONE, null, null, null);
                createDraftFromCourse(course);
                afterState.put("status", COURSE_STATUS_PUBLISHED);
                afterState.put("saleStatus", SALE_STATUS_STOP_SALE);
                afterState.put("offShelfStatus", OFF_SHELF_STATUS_NONE);
                afterState.put("offShelfReason", null);
                afterState.put("offShelfAuditRemark", null);
            } else {
                if (remark == null) {
                    throw AppException.badRequest(ErrorCodes.COURSE_INVALID_ACTION, "驳回时必须填写原因");
                }
                courseRepository.updateCourseOffShelf(courseId, OFF_SHELF_STATUS_REJECTED, course.offShelfReason(), remark, course.offShelfApplyAt());
                afterState.put("status", COURSE_STATUS_PUBLISHED);
                afterState.put("saleStatus", SALE_STATUS_ON_SALE);
                afterState.put("offShelfStatus", OFF_SHELF_STATUS_REJECTED);
                afterState.put("offShelfReason", course.offShelfReason());
                afterState.put("offShelfAuditRemark", remark);
            }
        }

        auditRepository.record(
                operatorId,
                "COURSE_AUDIT_" + action,
                "COURSE",
                String.valueOf(courseId),
                safeJson(beforeState),
                safeJson(afterState),
                RequestIdHolder.get()
        );
        return getTeacherCourseDetail(course.teacherId(), RoleConstants.TEACHER, courseId);
    }

    private CourseLessonCatalogResponse buildPublicLessonCatalog(CourseOverviewRecord course) {
        List<CourseLessonRecord> activeLessons = courseRepository.findLessonsByCourseId(course.id()).stream()
                .filter(item -> item.status() == 1)
                .toList();
        boolean owned = isOwned(course);
        int previewLessonCount = (int) activeLessons.stream()
                .filter(CourseLessonRecord::isTrial)
                .count();
        List<CourseLessonItem> list = activeLessons.stream()
                .map(lesson -> toPublicLessonItem(lesson, owned || (course.trialEnabled() && lesson.isTrial())))
                .toList();
        return new CourseLessonCatalogResponse(
                owned,
                course.trialEnabled(),
                activeLessons.size(),
                previewLessonCount,
                list
        );
    }

    private CourseLessonCatalogResponse buildTrialLessonCatalog(CourseOverviewRecord course) {
        List<CourseLessonRecord> activeLessons = courseRepository.findLessonsByCourseId(course.id()).stream()
                .filter(item -> item.status() == 1)
                .toList();
        int previewLessonCount = (int) activeLessons.stream()
                .filter(CourseLessonRecord::isTrial)
                .count();
        List<CourseLessonItem> list = activeLessons.stream()
                .map(lesson -> toPublicLessonItem(lesson, course.trialEnabled() && lesson.isTrial()))
                .toList();
        return new CourseLessonCatalogResponse(
                false,
                course.trialEnabled(),
                activeLessons.size(),
                previewLessonCount,
                list
        );
    }

    private List<AdminCourseReviewItem> buildAdminCourseReviews() {
        List<AdminCourseReviewItem> items = new ArrayList<>();
        for (AdminCourseReviewRecord record : courseRepository.findAdminCourseReviews(0, 1000)) {
            CourseDraftRecord draft = findDraftOrNull(record.id());
            if (draft != null
                    && record.saleStatus() == SALE_STATUS_STOP_SALE
                    && (draft.status() == COURSE_DRAFT_STATUS_PENDING || draft.status() == COURSE_DRAFT_STATUS_REJECTED)) {
                continue;
            }
            items.add(toAdminCourseReviewItem(record, draft));
        }
        for (CourseDraftRecord draft : courseRepository.findAllDrafts()) {
            if (draft.status() != COURSE_DRAFT_STATUS_PENDING && draft.status() != COURSE_DRAFT_STATUS_REJECTED) {
                continue;
            }
            CourseOverviewRecord course = courseRepository.findCourseById(draft.courseId()).orElse(null);
            if (course == null || course.saleStatus() != SALE_STATUS_STOP_SALE) {
                continue;
            }
            AdminCourseReviewRecord record = new AdminCourseReviewRecord(
                    course.id(),
                    course.teacherId(),
                    course.categoryId(),
                    course.title(),
                    course.coverUrl(),
                    course.courseType(),
                    course.contentForm(),
                    course.priceCent(),
                    course.payType(),
                    course.trialEnabled(),
                    course.status(),
                    course.saleStatus(),
                    course.currentVersionNo(),
                    course.auditRemark(),
                    course.offShelfStatus(),
                    course.offShelfReason(),
                    course.offShelfAuditRemark(),
                    course.offShelfApplyAt(),
                    course.hot(),
                    course.updatedAt(),
                    course.teacherName(),
                    course.categoryName(),
                    course.lessonCount(),
                    null,
                    null
            );
            items.add(toAdminCourseReviewItem(record, draft));
        }
        items.sort(Comparator
                .comparingInt((AdminCourseReviewItem item) -> "PENDING".equals(item.reviewStatus()) ? 0 : 1)
                .thenComparing(AdminCourseReviewItem::updatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing((AdminCourseReviewItem item) -> item.id(), Comparator.reverseOrder()));
        return items;
    }

    private void validateSubmitAudit(List<? extends Object> activeLessons, boolean freeCourse, boolean trialEnabled) {
        if (activeLessons.isEmpty()) {
            throw AppException.badRequest(ErrorCodes.COURSE_SUBMIT_REQUIRE_LESSON, "请先至少创建一个已启用课时，再提交审核");
        }
        if (!freeCourse && trialEnabled) {
            boolean hasTrialLesson = activeLessons.stream().anyMatch(item -> {
                if (item instanceof CourseLessonRecord lesson) {
                    return lesson.isTrial();
                }
                if (item instanceof CourseDraftLessonRecord lesson) {
                    return lesson.isTrial();
                }
                return false;
            });
            if (!hasTrialLesson) {
                throw AppException.badRequest(ErrorCodes.COURSE_TRIAL_REQUIRE_LESSON, "当前课程已开启试看，请至少添加一个可试看课时后再提交审核");
            }
        }
    }

    private void createDraftFromCourse(CourseOverviewRecord course) {
        CourseDraftRecord currentDraft = findDraftOrNull(course.id());
        if (currentDraft != null) {
            courseRepository.deleteDraftLessonsByDraftId(currentDraft.id());
            courseRepository.deleteCourseDraft(currentDraft.id());
        }
        long draftId = courseRepository.createCourseDraft(
                course.id(),
                course.teacherId(),
                course.categoryId(),
                course.title(),
                course.coverUrl(),
                course.courseType(),
                course.contentForm(),
                course.priceCent(),
                course.payType(),
                course.trialEnabled(),
                COURSE_DRAFT_STATUS_EDITING,
                null,
                course.currentVersionNo(),
                course.currentVersionNo() + 1,
                course.hot()
        );
        for (CourseLessonRecord lesson : courseRepository.findLessonsByCourseId(course.id())) {
            courseRepository.createDraftLesson(
                    draftId,
                    lesson.lessonType(),
                    lesson.title(),
                    lesson.mediaUrl(),
                    lesson.vodVideoId(),
                    lesson.contentHtml(),
                    lesson.externalPlatform(),
                    lesson.externalRef(),
                    lesson.externalUrl(),
                    lesson.durationSec(),
                    lesson.sort(),
                    lesson.status(),
                    lesson.isTrial()
            );
        }
    }

    private void publishDraftToCourse(CourseOverviewRecord course, CourseDraftRecord draft) {
        courseRepository.updateCourse(
                course.id(),
                draft.categoryId(),
                draft.title(),
                draft.coverUrl(),
                draft.courseType(),
                draft.contentForm(),
                draft.priceCent(),
                draft.payType(),
                draft.trialEnabled(),
                draft.hot()
        );
        courseRepository.updateCourseStatus(course.id(), COURSE_STATUS_PUBLISHED, null, LocalDateTime.now());
        courseRepository.updateCourseVersionAndSaleStatus(course.id(), SALE_STATUS_ON_SALE, draft.targetVersionNo(), LocalDateTime.now());
        courseRepository.updateCourseOffShelf(course.id(), OFF_SHELF_STATUS_NONE, null, null, null);
        for (CourseLessonRecord lesson : courseRepository.findLessonsByCourseId(course.id())) {
            courseRepository.deleteLesson(lesson.id());
        }
        for (CourseDraftLessonRecord lesson : courseRepository.findDraftLessonsByDraftId(draft.id())) {
            courseRepository.createLesson(
                    course.id(),
                    lesson.lessonType(),
                    lesson.title(),
                    lesson.mediaUrl(),
                    lesson.vodVideoId(),
                    lesson.contentHtml(),
                    lesson.externalPlatform(),
                    lesson.externalRef(),
                    lesson.externalUrl(),
                    lesson.durationSec(),
                    lesson.sort(),
                    lesson.status(),
                    lesson.isTrial()
            );
        }
        courseRepository.deleteDraftLessonsByDraftId(draft.id());
        courseRepository.deleteCourseDraft(draft.id());
    }

    private CourseOverviewRecord requirePublishedCourse(long courseId) {
        return courseRepository.findPublishedById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在或尚未上架"));
    }

    private CourseOverviewRecord requireTeacherOwnedCourse(long teacherId, long courseId) {
        CourseOverviewRecord course = courseRepository.findCourseById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在"));
        if (course.teacherId() != teacherId) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "只能管理自己的课程");
        }
        return course;
    }

    private CourseOverviewRecord requireAdminAuditableCourse(long courseId) {
        CourseOverviewRecord course = courseRepository.findCourseById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在"));
        CourseDraftRecord draft = findDraftOrNull(courseId);
        boolean reshelfPending = draft != null
                && course.saleStatus() == SALE_STATUS_STOP_SALE
                && draft.status() == COURSE_DRAFT_STATUS_PENDING;
        if (course.status() != COURSE_STATUS_PENDING
                && !(course.status() == COURSE_STATUS_PUBLISHED && course.offShelfStatus() == OFF_SHELF_STATUS_PENDING)
                && !reshelfPending) {
            throw AppException.badRequest(ErrorCodes.COURSE_STATUS_INVALID, "当前课程不在可审核状态");
        }
        return course;
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private CourseCategoryRecord requireActiveCategory(long categoryId) {
        return categoryCacheService.getActiveCategories().stream()
                .filter(item -> item.id() == categoryId)
                .findFirst()
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_CATEGORY_NOT_FOUND, "课程分类不存在或已停用"));
    }

    private void ensureTeacher(String roleType) {
        if (!RoleConstants.TEACHER.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅讲师可执行此操作");
        }
    }

    private void ensureAdmin(String roleType) {
        if (!RoleConstants.ADMIN.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅管理员可执行此操作");
        }
    }

    private void ensureEditable(CourseOverviewRecord course) {
        if (course.status() != COURSE_STATUS_DRAFT && course.status() != COURSE_STATUS_REJECTED) {
            throw AppException.badRequest(ErrorCodes.COURSE_EDIT_LOCKED, "课程需先下架进入草稿后才允许修改");
        }
    }

    private void ensureDraftEditable(CourseDraftRecord draft) {
        if (draft.status() != COURSE_DRAFT_STATUS_EDITING && draft.status() != COURSE_DRAFT_STATUS_REJECTED) {
            throw AppException.badRequest(ErrorCodes.COURSE_EDIT_LOCKED, "当前编辑版正在审核中，暂不可继续修改");
        }
    }

    private boolean isFreeCourse(CourseOverviewRecord course) {
        return course.priceCent() <= 0 || "FREE".equalsIgnoreCase(course.payType());
    }

    private boolean isFreeCourseDraft(CourseDraftRecord draft) {
        return draft.priceCent() <= 0 || "FREE".equalsIgnoreCase(draft.payType());
    }

    private boolean isDraftVisible(CourseOverviewRecord course, CourseDraftRecord draft) {
        return draft != null && course.saleStatus() == SALE_STATUS_STOP_SALE;
    }

    private CourseDraftRecord findDraftOrNull(long courseId) {
        return courseRepository.findDraftByCourseId(courseId).orElse(null);
    }

    private String workflowStatus(CourseOverviewRecord course, CourseDraftRecord draft) {
        if (draft != null && course.saleStatus() == SALE_STATUS_STOP_SALE) {
            if (draft.status() == COURSE_DRAFT_STATUS_PENDING) {
                return "RESHELF_PENDING";
            }
            return "STOP_SALE";
        }
        if (course.status() == COURSE_STATUS_PENDING) {
            return "PENDING";
        }
        if (course.status() == COURSE_STATUS_REJECTED) {
            return "REJECTED";
        }
        if (course.status() == COURSE_STATUS_DRAFT) {
            return "DRAFT";
        }
        if (course.offShelfStatus() == OFF_SHELF_STATUS_PENDING) {
            return "STOP_SALE_PENDING";
        }
        return course.saleStatus() == SALE_STATUS_STOP_SALE ? "STOP_SALE" : "ON_SALE";
    }

    private boolean isOwned(CourseOverviewRecord course) {
        if (isFreeCourse(course)) {
            return true;
        }
        UserPrincipal principal = AuthContext.current();
        return principal != null && courseRepository.hasCourseAccess(principal.userId(), course.id());
    }

    private boolean isFavorite(CourseOverviewRecord course) {
        UserPrincipal principal = AuthContext.current();
        return principal != null && interactionRepository.isFavoriteActive(principal.userId(), course.id());
    }

    private boolean isFollowing(CourseOverviewRecord course) {
        UserPrincipal principal = AuthContext.current();
        return principal != null && interactionRepository.isFollowActive(principal.userId(), course.teacherId());
    }

    private CategoryItem toCategoryItem(CourseCategoryRecord record) {
        return new CategoryItem(record.id(), record.parentId(), record.name(), record.sort());
    }

    private CourseCard toCourseCard(CourseOverviewRecord record) {
        return new CourseCard(
                record.id(),
                record.teacherId(),
                record.title(),
                record.coverUrl(),
                record.courseType(),
                record.contentForm(),
                record.priceCent(),
                record.payType(),
                record.trialEnabled(),
                record.hot(),
                record.buyCount(),
                record.avgRating(),
                record.reviewCount(),
                record.lessonCount(),
                isOwned(record),
                record.teacherName(),
                record.categoryName(),
                record.publishAt()
        );
    }

    private CourseLessonItem toPublicLessonItem(CourseLessonRecord record, boolean previewAvailable) {
        return new CourseLessonItem(
                record.id(),
                record.lessonType(),
                record.title(),
                previewAvailable ? record.mediaUrl() : null,
                previewAvailable ? record.vodVideoId() : null,
                previewAvailable ? record.contentHtml() : null,
                previewAvailable ? record.externalPlatform() : null,
                previewAvailable ? record.externalRef() : null,
                previewAvailable ? record.externalUrl() : null,
                record.durationSec(),
                record.sort(),
                previewAvailable,
                record.isTrial()
        );
    }

    private CourseLessonItem toTeacherLessonItem(CourseLessonRecord record) {
        return new CourseLessonItem(
                record.id(),
                record.lessonType(),
                record.title(),
                record.mediaUrl(),
                record.vodVideoId(),
                record.contentHtml(),
                record.externalPlatform(),
                record.externalRef(),
                record.externalUrl(),
                record.durationSec(),
                record.sort(),
                record.status() == 1,
                record.isTrial()
        );
    }

    private CourseLessonItem toTeacherLessonItem(CourseDraftLessonRecord record) {
        return new CourseLessonItem(
                record.id(),
                record.lessonType(),
                record.title(),
                record.mediaUrl(),
                record.vodVideoId(),
                record.contentHtml(),
                record.externalPlatform(),
                record.externalRef(),
                record.externalUrl(),
                record.durationSec(),
                record.sort(),
                record.status() == 1,
                record.isTrial()
        );
    }

    private TeacherCourseSummary toTeacherCourseSummary(CourseOverviewRecord record, CourseDraftRecord draft) {
        boolean useDraft = isDraftVisible(record, draft);
        String workflowStatus = workflowStatus(record, draft);
        int lessonCount = useDraft ? (int) courseRepository.countActiveDraftLessons(draft.id()) : record.lessonCount();
        return new TeacherCourseSummary(
                record.id(),
                useDraft ? draft.title() : record.title(),
                useDraft ? draft.coverUrl() : record.coverUrl(),
                useDraft ? draft.courseType() : record.courseType(),
                useDraft ? draft.contentForm() : record.contentForm(),
                useDraft ? draft.priceCent() : record.priceCent(),
                useDraft ? draft.payType() : record.payType(),
                useDraft ? draft.trialEnabled() : record.trialEnabled(),
                useDraft ? draft.hot() : record.hot(),
                record.status(),
                record.saleStatus(),
                record.currentVersionNo(),
                workflowStatus,
                record.auditRemark(),
                record.offShelfStatus(),
                record.offShelfReason(),
                record.offShelfAuditRemark(),
                draft == null ? null : draft.status(),
                draft == null ? null : draft.auditRemark(),
                record.offShelfApplyAt(),
                record.buyCount(),
                lessonCount,
                record.categoryName(),
                record.publishAt(),
                useDraft ? draft.updatedAt() : record.updatedAt()
        );
    }

    private TeacherCourseDetailResponse toTeacherCourseDetail(CourseOverviewRecord course, CourseDraftRecord draft) {
        boolean useDraft = isDraftVisible(course, draft);
        DeletedLearnedLessonWarning warning = resolveDeletedLearnedLessonWarning(course.id());
        List<CourseLessonItem> lessons = useDraft
                ? courseRepository.findDraftLessonsByDraftId(draft.id()).stream().map(this::toTeacherLessonItem).toList()
                : courseRepository.findLessonsByCourseId(course.id()).stream().map(this::toTeacherLessonItem).toList();
        long paidOrderCount = courseRepository.countPaidOrdersByCourseId(course.id());
        long paidAmountCent = courseRepository.sumPaidAmountByCourseId(course.id());
        long recentLearnerCount = courseRepository.countRecentLearnersByCourseId(course.id(), 7);
        return new TeacherCourseDetailResponse(
                course.id(),
                useDraft ? draft.categoryId() : course.categoryId(),
                useDraft ? draft.title() : course.title(),
                useDraft ? draft.coverUrl() : course.coverUrl(),
                useDraft ? draft.courseType() : course.courseType(),
                useDraft ? draft.contentForm() : course.contentForm(),
                useDraft ? draft.priceCent() : course.priceCent(),
                useDraft ? draft.payType() : course.payType(),
                useDraft ? draft.trialEnabled() : course.trialEnabled(),
                useDraft ? draft.hot() : course.hot(),
                course.status(),
                course.saleStatus(),
                useDraft ? draft.targetVersionNo() : course.currentVersionNo(),
                workflowStatus(course, draft),
                course.auditRemark(),
                course.offShelfStatus(),
                course.offShelfReason(),
                course.offShelfAuditRemark(),
                draft == null ? null : draft.status(),
                draft == null ? null : draft.auditRemark(),
                course.offShelfApplyAt(),
                course.buyCount(),
                paidOrderCount,
                paidAmountCent,
                recentLearnerCount,
                lessons.size(),
                course.teacherName(),
                course.categoryName(),
                course.publishAt(),
                useDraft ? draft.updatedAt() : course.updatedAt(),
                warning.hasDeletedLearnedLessons(),
                warning.deletedLearnedLessonTitles(),
                lessons
        );
    }

    private AdminPendingCourseItem toAdminPendingCourseItem(CourseOverviewRecord record, CourseDraftRecord draft) {
        boolean useDraft = isDraftVisible(record, draft);
        return new AdminPendingCourseItem(
                record.id(),
                record.teacherId(),
                record.teacherName(),
                useDraft ? draft.title() : record.title(),
                useDraft ? draft.coverUrl() : record.coverUrl(),
                useDraft ? draft.courseType() : record.courseType(),
                useDraft ? draft.contentForm() : record.contentForm(),
                useDraft ? draft.priceCent() : record.priceCent(),
                useDraft ? draft.payType() : record.payType(),
                useDraft ? draft.trialEnabled() : record.trialEnabled(),
                useDraft ? draft.hot() : record.hot(),
                record.status(),
                record.saleStatus(),
                useDraft ? draft.targetVersionNo() : record.currentVersionNo(),
                record.offShelfStatus(),
                record.offShelfReason(),
                record.offShelfApplyAt(),
                draft == null ? null : draft.status(),
                workflowStatus(record, draft),
                useDraft ? (int) courseRepository.countActiveDraftLessons(draft.id()) : record.lessonCount(),
                record.categoryName(),
                useDraft ? draft.updatedAt() : record.updatedAt()
        );
    }

    private AdminCourseReviewItem toAdminCourseReviewItem(AdminCourseReviewRecord record, CourseDraftRecord draft) {
        DeletedLearnedLessonWarning warning = resolveDeletedLearnedLessonWarning(record.id());
        String requestType;
        String reviewStatus;
        String reviewRemark = null;

        if (draft != null && record.saleStatus() == SALE_STATUS_STOP_SALE && draft.status() == COURSE_DRAFT_STATUS_PENDING) {
            requestType = "RESHELF";
            reviewStatus = "PENDING";
        } else if (draft != null && record.saleStatus() == SALE_STATUS_STOP_SALE && draft.status() == COURSE_DRAFT_STATUS_REJECTED) {
            requestType = "RESHELF";
            reviewStatus = "REJECT";
            reviewRemark = draft.auditRemark();
        } else if (record.status() == COURSE_STATUS_PENDING) {
            requestType = "ON_SHELF";
            reviewStatus = "PENDING";
        } else if (record.status() == COURSE_STATUS_PUBLISHED && record.offShelfStatus() == OFF_SHELF_STATUS_PENDING) {
            requestType = "STOP_SALE";
            reviewStatus = "PENDING";
        } else if (record.offShelfStatus() == OFF_SHELF_STATUS_REJECTED) {
            requestType = "STOP_SALE";
            reviewStatus = "REJECT";
            reviewRemark = record.offShelfAuditRemark();
        } else if (record.saleStatus() == SALE_STATUS_STOP_SALE) {
            requestType = "STOP_SALE";
            reviewStatus = "PASS";
        } else if (record.status() == COURSE_STATUS_REJECTED) {
            requestType = "ON_SHELF";
            reviewStatus = "REJECT";
            reviewRemark = record.auditRemark();
        } else {
            requestType = "ON_SHELF";
            reviewStatus = "COURSE_AUDIT_REJECT".equals(record.auditAction()) ? "REJECT" : "PASS";
            reviewRemark = "REJECT".equals(reviewStatus) ? record.auditRemark() : null;
        }

        boolean useDraft = draft != null && ("RESHELF".equals(requestType) || record.saleStatus() == SALE_STATUS_STOP_SALE);
        long paidOrderCount = courseRepository.countPaidOrdersByCourseId(record.id());
        long paidAmountCent = courseRepository.sumPaidAmountByCourseId(record.id());
        long recentLearnerCount = courseRepository.countRecentLearnersByCourseId(record.id(), 7);
        return new AdminCourseReviewItem(
                record.id(),
                record.teacherId(),
                record.teacherName(),
                useDraft ? draft.title() : record.title(),
                useDraft ? draft.coverUrl() : record.coverUrl(),
                useDraft ? draft.courseType() : record.courseType(),
                useDraft ? draft.contentForm() : record.contentForm(),
                useDraft ? draft.priceCent() : record.priceCent(),
                useDraft ? draft.payType() : record.payType(),
                useDraft ? draft.trialEnabled() : record.trialEnabled(),
                useDraft ? draft.hot() : record.hot(),
                record.status(),
                record.saleStatus(),
                useDraft ? draft.targetVersionNo() : record.currentVersionNo(),
                record.offShelfStatus(),
                record.offShelfReason(),
                record.offShelfApplyAt(),
                draft == null ? null : draft.status(),
                draft == null ? null : draft.auditRemark(),
                useDraft ? (int) courseRepository.countActiveDraftLessons(draft.id()) : record.lessonCount(),
                record.categoryName(),
                useDraft ? draft.updatedAt() : record.updatedAt(),
                requestType,
                reviewStatus,
                reviewRemark,
                courseRepository.findCourseById(record.id()).map(CourseOverviewRecord::buyCount).orElse(0L),
                paidOrderCount,
                paidAmountCent,
                recentLearnerCount,
                record.auditedAt(),
                warning.hasDeletedLearnedLessons(),
                warning.deletedLearnedLessonTitles()
        );
    }

    private DeletedLearnedLessonWarning resolveDeletedLearnedLessonWarning(long courseId) {
        List<String> titles = new ArrayList<>();
        for (AuditLogRow row : auditRepository.findCourseLessonDeleteLogs(courseId)) {
            Map<String, Object> payload = parseJsonObject(row.afterJson());
            if (!asBoolean(payload.get("hasLearningRecord"))) {
                continue;
            }
            String title = trimToNull(String.valueOf(payload.getOrDefault("title", "")));
            if (title != null && !titles.contains(title)) {
                titles.add(title);
            }
        }
        return new DeletedLearnedLessonWarning(!titles.isEmpty(), List.copyOf(titles));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJsonObject(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private boolean asBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        return value != null && "true".equalsIgnoreCase(String.valueOf(value));
    }

    private Map<String, Object> buildCourseUpdateBeforeState(CourseOverviewRecord course, CourseDraftRecord draft) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("status", course.status());
        state.put("title", course.title());
        state.put("draftId", draft == null ? null : draft.id());
        return state;
    }

    private Map<String, Object> buildCourseUpdateAfterState(
            TeacherCourseUpsertRequest request,
            CourseCategoryRecord category,
            CourseOverviewRecord course,
            CourseDraftRecord draft
    ) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("title", request.title().trim());
        state.put("categoryId", category.id());
        state.put("status", course.status());
        state.put("workflowStatus", workflowStatus(course, draft));
        return state;
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private PreparedLessonPayload prepareLessonPayload(TeacherLessonUpsertRequest request) {
        String lessonType = request.lessonType().trim();
        String title = request.title().trim();
        String mediaUrl = trimToNull(request.mediaUrl());
        String vodVideoId = trimToNull(request.vodVideoId());
        String contentHtml = trimToNull(request.contentHtml());
        String externalPlatform = trimToNull(request.externalPlatform());
        String externalRef = trimToNull(request.externalRef());
        String externalUrl = trimToNull(request.externalUrl());

        switch (lessonType) {
            case "VIDEO" -> {
                if (mediaUrl == null && vodVideoId == null) {
                    throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "视频课时必须提供媒体地址或阿里云 VOD 视频 ID");
                }
                contentHtml = null;
                externalPlatform = null;
                externalRef = null;
                externalUrl = null;
            }
            case "AUDIO" -> {
                if (mediaUrl == null) {
                    throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "音频课时必须提供媒体地址");
                }
                vodVideoId = null;
                contentHtml = null;
                externalPlatform = null;
                externalRef = null;
                externalUrl = null;
            }
            case "TEXT" -> {
                if (contentHtml == null) {
                    throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "图文课时必须提供正文内容");
                }
                mediaUrl = null;
                vodVideoId = null;
                externalPlatform = null;
                externalRef = null;
                externalUrl = null;
            }
            case "LIVE" -> {
                mediaUrl = null;
                vodVideoId = null;
                externalPlatform = null;
                externalRef = null;
                externalUrl = null;
            }
            case "EXTERNAL_VIDEO" -> {
                if (externalPlatform == null) {
                    throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "外链视频课时必须指定平台");
                }
                if (!"BILIBILI".equals(externalPlatform)) {
                    throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "当前仅支持 BILIBILI 外链视频");
                }
                if (externalUrl == null) {
                    throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "外链视频课时必须提供可嵌入地址");
                }
                mediaUrl = null;
                vodVideoId = null;
            }
            default -> throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "课时类型不合法");
        }

        return new PreparedLessonPayload(
                lessonType,
                title,
                mediaUrl,
                vodVideoId,
                contentHtml,
                externalPlatform,
                externalRef,
                externalUrl,
                request.durationSec(),
                request.sort(),
                request.status(),
                request.trial()
        );
    }

    private String normalizeContentType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        return switch (normalized) {
            case "LIVE", "TEXT", "VIDEO", "AUDIO" -> normalized;
            default -> null;
        };
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private record PreparedLessonPayload(
            String lessonType,
            String title,
            String mediaUrl,
            String vodVideoId,
            String contentHtml,
            String externalPlatform,
            String externalRef,
            String externalUrl,
            int durationSec,
            int sort,
            int status,
            boolean isTrial
    ) {
    }

    private record DeletedLearnedLessonWarning(
            boolean hasDeletedLearnedLessons,
            List<String> deletedLearnedLessonTitles
    ) {
    }
}
