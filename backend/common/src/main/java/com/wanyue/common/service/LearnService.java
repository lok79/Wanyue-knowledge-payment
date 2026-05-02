package com.wanyue.common.service;

import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.CourseLearningProgressRecord;
import com.wanyue.common.db.CourseLessonAiAssetRecord;
import com.wanyue.common.db.CourseLessonAiAssetRepository;
import com.wanyue.common.db.CourseLessonRecord;
import com.wanyue.common.db.CourseOverviewRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.LearnRepository;
import com.wanyue.common.db.OwnedCourseRecord;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.LearnDtos.CourseProgressResponse;
import com.wanyue.common.dto.LearnDtos.CertificateItem;
import com.wanyue.common.dto.LearnDtos.LearnCourseLessonsResponse;
import com.wanyue.common.dto.LearnDtos.LearnLessonDetailResponse;
import com.wanyue.common.dto.LearnDtos.LearnLessonProgressItem;
import com.wanyue.common.dto.LearnDtos.LessonAiAssetResponse;
import com.wanyue.common.dto.LearnDtos.LessonPlayAuthResponse;
import com.wanyue.common.dto.LearnDtos.LessonProgressItem;
import com.wanyue.common.dto.LearnDtos.MyCourseItem;
import com.wanyue.common.dto.LearnDtos.MyCourseListResponse;
import com.wanyue.common.dto.LearnDtos.ProgressReportRequest;
import com.wanyue.common.dto.LearnDtos.ProgressReportResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class LearnService {
    private static final int REQUIRED_COVERAGE_PERCENT = 85;
    private static final int MAX_WATCH_RANGE_SECONDS = 30;

    private final LearnRepository learnRepository;
    private final CourseRepository courseRepository;
    private final CourseLessonAiAssetRepository courseLessonAiAssetRepository;
    private final UserRepository userRepository;
    private final AliyunVodService aliyunVodService;
    private final CheckinService checkinService;
    private final CertificateService certificateService;
    private final LearningPlanFlowService learningPlanFlowService;

    public LearnService(
            LearnRepository learnRepository,
            CourseRepository courseRepository,
            CourseLessonAiAssetRepository courseLessonAiAssetRepository,
            UserRepository userRepository,
            AliyunVodService aliyunVodService,
            CheckinService checkinService,
            CertificateService certificateService,
            LearningPlanFlowService learningPlanFlowService
    ) {
        this.learnRepository = learnRepository;
        this.courseRepository = courseRepository;
        this.courseLessonAiAssetRepository = courseLessonAiAssetRepository;
        this.userRepository = userRepository;
        this.aliyunVodService = aliyunVodService;
        this.checkinService = checkinService;
        this.certificateService = certificateService;
        this.learningPlanFlowService = learningPlanFlowService;
    }

    public MyCourseListResponse getMyCourses(long userId) {
        requireActiveUser(userId);
        List<OwnedCourseRecord> courses = learnRepository.findOwnedCourses(userId);
        if (courses.isEmpty()) {
            return new MyCourseListResponse(List.of(), 0);
        }
        Map<Long, Long> certificateIdByCourseId = certificateService.getMyCertificates(userId).list().stream()
                .collect(Collectors.toMap(CertificateItem::courseId, CertificateItem::id, (left, right) -> left, LinkedHashMap::new));
        List<Long> courseIds = courses.stream().map(OwnedCourseRecord::courseId).toList();
        Map<Long, List<CourseLessonRecord>> lessonsByCourse = groupLessons(courseRepository.findActiveLessonsByCourseIds(courseIds));
        Map<Long, List<CourseLearningProgressRecord>> progressByCourse = learnRepository.findProgressByCourseIds(userId, courseIds).stream()
                .collect(Collectors.groupingBy(CourseLearningProgressRecord::courseId));

        List<MyCourseItem> list = courses.stream()
                .map(course -> toMyCourseItem(
                        course,
                        lessonsByCourse.getOrDefault(course.courseId(), List.of()),
                        progressByCourse.getOrDefault(course.courseId(), List.of()),
                        certificateIdByCourseId.get(course.courseId())
                ))
                .sorted(Comparator
                        .comparing((MyCourseItem item) -> item.lastLearnAt() == null ? LocalDateTime.MIN : item.lastLearnAt())
                        .reversed()
                        .thenComparing(MyCourseItem::courseId, Comparator.reverseOrder()))
                .toList();
        return new MyCourseListResponse(list, list.size());
    }

    public LearnCourseLessonsResponse getCourseLessons(long userId, long courseId) {
        requireActiveUser(userId);
        CourseOverviewRecord course = requireAccessibleCourse(userId, courseId);
        List<CourseLessonRecord> lessons = activeLessons(courseId);
        ProgressSnapshot snapshot = buildSnapshot(lessons, learnRepository.findProgressByCourseId(userId, courseId));
        List<LearnLessonProgressItem> list = lessons.stream()
                .map(lesson -> toLessonProgressItem(lesson, snapshot.progressByLessonId().get(lesson.id()), isLessonUnlocked(lessons, snapshot.progressByLessonId(), lesson.id())))
                .toList();
        return new LearnCourseLessonsResponse(
                course.id(),
                course.title(),
                course.coverUrl(),
                course.teacherName(),
                course.courseType(),
                course.contentForm(),
                lessons.size(),
                snapshot.learnedLessonCount(),
                snapshot.overallProgressPercent(),
                snapshot.overallProgressPercentDecimal(),
                snapshot.recentLessonId(),
                list
        );
    }

    public LearnLessonDetailResponse getLessonDetail(long userId, long lessonId) {
        requireActiveUser(userId);
        CourseLessonRecord lesson = courseRepository.findActiveLessonById(lessonId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在或未启用"));
        CourseOverviewRecord course = requireAccessibleCourse(userId, lesson.courseId());
        List<CourseLessonRecord> lessons = activeLessons(course.id());
        Map<Long, CourseLearningProgressRecord> progressByLessonId = learnRepository.findProgressByCourseId(userId, course.id()).stream()
                .collect(Collectors.toMap(CourseLearningProgressRecord::lessonId, item -> item, (left, right) -> left, LinkedHashMap::new));
        if (!isLessonUnlocked(lessons, progressByLessonId, lesson.id())) {
            throw AppException.forbidden(ErrorCodes.LEARN_ACCESS_DENIED, "上一课时有效观看覆盖率未达到 85%，暂不能进入下一课时");
        }
        int lessonIndex = findLessonIndex(lessons, lesson.id());
        CourseLearningProgressRecord progress = progressByLessonId.get(lesson.id());
        CourseLessonAiAssetRecord aiAsset = courseLessonAiAssetRepository.findByLessonId(lesson.id()).orElse(null);
        int progressSec = effectiveResumePosition(lesson, progress);
        int progressPercent = displayProgressPercent(lesson, progress == null ? 0 : progress.effectiveCoveragePercent());
        double progressPercentDecimal = displayProgressPercentDecimal(lesson, exactLessonCoveragePercent(lesson, progress));
        int watchedSeconds = progress == null ? 0 : Math.max(progress.watchedSeconds(), 0);
        return new LearnLessonDetailResponse(
                course.id(),
                course.title(),
                course.coverUrl(),
                course.teacherName(),
                course.courseType(),
                lesson.id(),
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
                progressSec,
                progressPercent,
                progressPercentDecimal,
                progressSec,
                watchedSeconds,
                requiredCoveragePercent(lesson),
                true,
                isCompleted(lesson, progressPercent),
                parseRanges(progress == null ? null : progress.watchedRanges()),
                progress == null ? null : progress.lastLearnAt(),
                aiAsset == null ? null : aiAsset.subtitleSrtUrl(),
                aiAsset == null ? null : aiAsset.subtitleVttUrl(),
                aiAsset == null ? null : aiAsset.aiSummary(),
                lessonIndex > 0 ? lessons.get(lessonIndex - 1).id() : null,
                lessonIndex >= 0 && lessonIndex < lessons.size() - 1 ? lessons.get(lessonIndex + 1).id() : null
        );
    }

    public LessonPlayAuthResponse getLessonPlayAuth(long userId, long lessonId) {
        requireActiveUser(userId);
        CourseLessonRecord lesson = courseRepository.findActiveLessonById(lessonId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在或未启用"));
        CourseOverviewRecord course = requireAccessibleCourse(userId, lesson.courseId());
        List<CourseLessonRecord> lessons = activeLessons(course.id());
        Map<Long, CourseLearningProgressRecord> progressByLessonId = learnRepository.findProgressByCourseId(userId, course.id()).stream()
                .collect(Collectors.toMap(CourseLearningProgressRecord::lessonId, item -> item, (left, right) -> left, LinkedHashMap::new));
        if (!isLessonUnlocked(lessons, progressByLessonId, lesson.id())) {
            throw AppException.forbidden(ErrorCodes.LEARN_ACCESS_DENIED, "上一课时有效观看覆盖率未达到 85%，暂不能播放下一课时");
        }
        if (!"VIDEO".equalsIgnoreCase(lesson.lessonType())) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "当前课时不是视频课时，无法获取播放凭证");
        }
        if (lesson.vodVideoId() == null || lesson.vodVideoId().isBlank()) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "当前课时未配置阿里云 VOD 视频 ID");
        }
        CourseLessonAiAssetRecord aiAsset = courseLessonAiAssetRepository.findByLessonId(lesson.id()).orElse(null);
        String playAuth = aliyunVodService.getVideoPlayAuth(lesson.vodVideoId());
        return new LessonPlayAuthResponse(
                lesson.id(),
                lesson.vodVideoId(),
                playAuth,
                aliyunVodService.getVideoPlayUrl(lesson.vodVideoId()),
                aiAsset == null ? null : aiAsset.subtitleSrtUrl(),
                aiAsset == null ? null : aiAsset.subtitleVttUrl()
        );
    }

    public LessonAiAssetResponse getLessonAiAsset(long userId, long lessonId) {
        requireActiveUser(userId);
        CourseLessonRecord lesson = courseRepository.findActiveLessonById(lessonId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在或未启用"));
        CourseOverviewRecord course = requireAccessibleCourse(userId, lesson.courseId());
        List<CourseLessonRecord> lessons = activeLessons(course.id());
        Map<Long, CourseLearningProgressRecord> progressByLessonId = learnRepository.findProgressByCourseId(userId, course.id()).stream()
                .collect(Collectors.toMap(CourseLearningProgressRecord::lessonId, item -> item, (left, right) -> left, LinkedHashMap::new));
        if (!isLessonUnlocked(lessons, progressByLessonId, lesson.id())) {
            throw AppException.forbidden(ErrorCodes.LEARN_ACCESS_DENIED, "上一课时有效观看覆盖率未达到 85%，暂不能查看当前课时 AI 资料");
        }
        CourseLessonAiAssetRecord asset = courseLessonAiAssetRepository.findByLessonId(lesson.id()).orElse(null);
        if (asset == null) {
            return new LessonAiAssetResponse(
                    lesson.id(),
                    "PENDING",
                    null,
                    false,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null
            );
        }
        boolean transcriptReady = asset.subtitleSrtUrl() != null
                || asset.subtitleVttUrl() != null
                || asset.transcriptJsonUrl() != null;
        return new LessonAiAssetResponse(
                lesson.id(),
                asset.transcriptStatus(),
                asset.transcriptProvider(),
                transcriptReady,
                asset.transcriptJsonUrl(),
                asset.subtitleSrtUrl(),
                asset.subtitleVttUrl(),
                asset.aiSummary(),
                asset.transcriptGeneratedAt(),
                asset.summaryGeneratedAt()
        );
    }

    @Transactional
    public ProgressReportResponse reportProgress(long userId, ProgressReportRequest request) {
        requireActiveUser(userId);
        requireAccessibleCourse(userId, request.courseId());
        CourseLessonRecord lesson = courseRepository.findLessonById(request.courseId(), request.lessonId())
                .filter(item -> item.status() == 1)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在或不属于当前课程"));

        CourseLearningProgressRecord existing = learnRepository.findProgressByUserAndLesson(userId, lesson.id()).orElse(null);
        ProgressState nextState = buildNextProgressState(lesson, existing, request);
        if (requiresCoverageTracking(lesson)) {
            courseRepository.updateLessonDurationIfGreater(lesson.id(), nextState.durationSec());
        }
        LocalDateTime lastLearnAt = LocalDateTime.now();
        learnRepository.saveOrUpdateProgress(
                userId,
                request.courseId(),
                request.lessonId(),
                nextState.lastPositionSec(),
                nextState.coveragePercent(),
                nextState.lastPositionSec(),
                nextState.watchedSeconds(),
                nextState.coveragePercent(),
                serializeRanges(nextState.ranges()),
                lastLearnAt
        );
        learningPlanFlowService.onCourseLearned(userId, request.courseId());
        checkinService.checkin(userId, Math.max(5, nextState.watchedSeconds() - (existing == null ? 0 : existing.watchedSeconds())));
        var issuedCertificate = certificateService.tryIssueCertificate(userId, request.courseId());
        return new ProgressReportResponse(
                true,
                lastLearnAt,
                nextState.lastPositionSec(),
                displayProgressPercent(lesson, nextState.coveragePercent()),
                displayProgressPercentDecimal(lesson, nextState.coveragePercentDecimal()),
                nextState.lastPositionSec(),
                nextState.watchedSeconds(),
                isCompleted(lesson, nextState.coveragePercent()),
                issuedCertificate,
                issuedCertificate != null && issuedCertificate.completedAt() != null && issuedCertificate.completedAt().isAfter(lastLearnAt.minusSeconds(5))
        );
    }

    public CourseProgressResponse getCourseProgress(long userId, long courseId) {
        requireActiveUser(userId);
        requireAccessibleCourse(userId, courseId);
        List<CourseLessonRecord> lessons = activeLessons(courseId);
        ProgressSnapshot snapshot = buildSnapshot(lessons, learnRepository.findProgressByCourseId(userId, courseId));
        List<LessonProgressItem> list = lessons.stream()
                .map(lesson -> {
                    CourseLearningProgressRecord progress = snapshot.progressByLessonId().get(lesson.id());
                    int progressSec = effectiveResumePosition(lesson, progress);
                    int progressPercent = displayProgressPercent(lesson, progress == null ? 0 : progress.effectiveCoveragePercent());
                    boolean unlocked = isLessonUnlocked(lessons, snapshot.progressByLessonId(), lesson.id());
                    return new LessonProgressItem(
                            lesson.id(),
                            progressSec,
                            progressPercent,
                            displayProgressPercentDecimal(lesson, exactLessonCoveragePercent(lesson, progress)),
                            progressSec,
                            progress == null ? 0 : Math.max(progress.watchedSeconds(), 0),
                            requiredCoveragePercent(lesson),
                            unlocked,
                            isCompleted(lesson, progressPercent),
                            progress == null ? null : progress.lastLearnAt()
                    );
                })
                .toList();
        return new CourseProgressResponse(
                courseId,
                lessons.size(),
                snapshot.learnedLessonCount(),
                snapshot.overallProgressPercent(),
                snapshot.overallProgressPercentDecimal(),
                snapshot.recentLessonId(),
                list
        );
    }

    private ProgressState buildNextProgressState(CourseLessonRecord lesson, CourseLearningProgressRecord existing, ProgressReportRequest request) {
        int durationSec = resolveProgressDurationSec(lesson, request);
        int requestedPosition = request.lastPositionSec() == null ? request.progressSec() : request.lastPositionSec();
        int lastPositionSec = clamp(requestedPosition, 0, durationSec > 0 ? durationSec : 86400);
        List<WatchRange> ranges = new ArrayList<>(toWatchRanges(parseRanges(existing == null ? null : existing.watchedRanges())));

        if (requiresCoverageTracking(lesson) && durationSec > 0) {
            ranges.addAll(sanitizeRanges(request.watchedRanges(), durationSec));
            ranges = mergeRanges(ranges);
            int watchedSeconds = totalWatchedSeconds(ranges);
            int coveragePercent = Math.min(100, Math.round((watchedSeconds * 100f) / durationSec));
            double coveragePercentDecimal = roundOneDecimal(Math.min(100, (watchedSeconds * 100.0) / durationSec));
            return new ProgressState(lastPositionSec, watchedSeconds, coveragePercent, coveragePercentDecimal, durationSec, ranges);
        }

        int requestedPercent = Math.min(Math.max(request.progressPercent(), 0), 100);
        int progressPercent = durationSec > 0
                ? Math.min(100, Math.round((lastPositionSec * 100f) / durationSec))
                : requestedPercent;
        double progressPercentDecimal = Math.max(progressPercent, requestedPercent);
        return new ProgressState(lastPositionSec, lastPositionSec, Math.max(progressPercent, requestedPercent), progressPercentDecimal, durationSec, ranges);
    }

    private List<WatchRange> sanitizeRanges(List<List<Integer>> requestRanges, int durationSec) {
        if (requestRanges == null || requestRanges.isEmpty()) {
            return List.of();
        }
        List<WatchRange> ranges = new ArrayList<>();
        for (List<Integer> item : requestRanges) {
            if (item == null || item.size() < 2 || item.get(0) == null || item.get(1) == null) {
                continue;
            }
            int start = clamp(Math.min(item.get(0), item.get(1)), 0, durationSec);
            int end = clamp(Math.max(item.get(0), item.get(1)), 0, durationSec);
            if (end <= start) {
                continue;
            }
            if (end - start > MAX_WATCH_RANGE_SECONDS) {
                end = start + MAX_WATCH_RANGE_SECONDS;
            }
            ranges.add(new WatchRange(start, end));
        }
        return ranges;
    }

    private int resolveProgressDurationSec(CourseLessonRecord lesson, ProgressReportRequest request) {
        int configuredDurationSec = Math.max(lesson.durationSec(), 0);
        int reportedDurationSec = request.durationSec() == null ? 0 : Math.max(request.durationSec(), 0);
        if (requiresCoverageTracking(lesson)) {
            return Math.max(configuredDurationSec, reportedDurationSec);
        }
        return configuredDurationSec > 0 ? configuredDurationSec : reportedDurationSec;
    }

    private List<WatchRange> mergeRanges(List<WatchRange> ranges) {
        if (ranges.isEmpty()) {
            return List.of();
        }
        List<WatchRange> sorted = ranges.stream()
                .filter(item -> item.end() > item.start())
                .sorted(Comparator.comparingInt(WatchRange::start).thenComparingInt(WatchRange::end))
                .toList();
        List<WatchRange> merged = new ArrayList<>();
        for (WatchRange item : sorted) {
            if (merged.isEmpty()) {
                merged.add(item);
                continue;
            }
            WatchRange last = merged.get(merged.size() - 1);
            if (item.start() <= last.end() + 1) {
                merged.set(merged.size() - 1, new WatchRange(last.start(), Math.max(last.end(), item.end())));
            } else {
                merged.add(item);
            }
        }
        return merged;
    }

    private int totalWatchedSeconds(List<WatchRange> ranges) {
        int total = 0;
        for (WatchRange range : ranges) {
            total += Math.max(0, range.end() - range.start());
        }
        return total;
    }

    private String serializeRanges(List<WatchRange> ranges) {
        if (ranges == null || ranges.isEmpty()) {
            return "[]";
        }
        return ranges.stream()
                .map(range -> "[" + range.start() + "," + range.end() + "]")
                .collect(Collectors.joining(",", "[", "]"));
    }

    private List<List<Integer>> parseRanges(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        List<List<Integer>> ranges = new ArrayList<>();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\[(\\d+)\\s*,\\s*(\\d+)\\]").matcher(value);
        while (matcher.find()) {
            ranges.add(List.of(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))));
        }
        return ranges;
    }

    private List<WatchRange> toWatchRanges(List<List<Integer>> ranges) {
        if (ranges == null || ranges.isEmpty()) {
            return List.of();
        }
        List<WatchRange> result = new ArrayList<>();
        for (List<Integer> item : ranges) {
            if (item != null && item.size() >= 2 && item.get(0) != null && item.get(1) != null && item.get(1) > item.get(0)) {
                result.add(new WatchRange(item.get(0), item.get(1)));
            }
        }
        return result;
    }

    private CourseOverviewRecord requireAccessibleCourse(long userId, long courseId) {
        CourseOverviewRecord course = courseRepository.findCourseById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在"));
        if (course.status() != 2) {
            throw AppException.forbidden(ErrorCodes.LEARN_ACCESS_DENIED, "课程尚未上架，暂不可学习");
        }
        if (isFreeCourse(course)) {
            ensureCourseAddedToMyCourses(userId, courseId);
            return course;
        }
        if (courseRepository.hasCourseAccess(userId, courseId)) {
            return course;
        }
        throw AppException.forbidden(ErrorCodes.LEARN_ACCESS_DENIED, "当前课程未开通学习权限");
    }

    private boolean isFreeCourse(CourseOverviewRecord course) {
        return course.priceCent() <= 0 || "FREE".equalsIgnoreCase(course.payType());
    }

    private void ensureCourseAddedToMyCourses(long userId, long courseId) {
        if (courseRepository.hasCourseAccess(userId, courseId)) {
            return;
        }
        learnRepository.ensureCourseAccess(userId, courseId);
    }

    private List<CourseLessonRecord> activeLessons(long courseId) {
        return courseRepository.findLessonsByCourseId(courseId).stream()
                .filter(item -> item.status() == 1)
                .toList();
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private MyCourseItem toMyCourseItem(
            OwnedCourseRecord course,
            List<CourseLessonRecord> lessons,
            List<CourseLearningProgressRecord> progressList,
            Long certificateId
    ) {
        ProgressSnapshot snapshot = buildSnapshot(lessons, progressList);
        CourseLessonRecord continueLesson = null;
        if (snapshot.recentLessonId() != null) {
            continueLesson = lessons.stream().filter(item -> item.id() == snapshot.recentLessonId()).findFirst().orElse(null);
        }
        if (continueLesson == null && !lessons.isEmpty()) {
            continueLesson = lessons.get(0);
        }
        return new MyCourseItem(
                course.courseId(),
                course.title(),
                course.coverUrl(),
                course.courseType(),
                course.contentForm(),
                course.teacherName(),
                course.lessonCount(),
                snapshot.learnedLessonCount(),
                snapshot.overallProgressPercent(),
                snapshot.overallProgressPercentDecimal(),
                continueLesson == null ? null : continueLesson.id(),
                continueLesson == null ? null : continueLesson.title(),
                snapshot.lastLearnAt(),
                course.orderId() > 0,
                certificateId
        );
    }

    private LearnLessonProgressItem toLessonProgressItem(CourseLessonRecord lesson, CourseLearningProgressRecord progress, boolean unlocked) {
        int progressSec = effectiveResumePosition(lesson, progress);
        int progressPercent = displayProgressPercent(lesson, progress == null ? 0 : progress.effectiveCoveragePercent());
        return new LearnLessonProgressItem(
                lesson.id(),
                lesson.lessonType(),
                lesson.title(),
                lesson.durationSec(),
                lesson.sort(),
                progressSec,
                progressPercent,
                displayProgressPercentDecimal(lesson, exactLessonCoveragePercent(lesson, progress)),
                progressSec,
                progress == null ? 0 : Math.max(progress.watchedSeconds(), 0),
                requiredCoveragePercent(lesson),
                unlocked,
                progress == null ? null : progress.lastLearnAt(),
                isCompleted(lesson, progressPercent)
        );
    }

    private ProgressSnapshot buildSnapshot(List<CourseLessonRecord> lessons, List<CourseLearningProgressRecord> progressList) {
        Map<Long, CourseLearningProgressRecord> progressByLessonId = new LinkedHashMap<>();
        CourseLearningProgressRecord recent = null;
        for (CourseLearningProgressRecord progress : progressList) {
            CourseLearningProgressRecord current = progressByLessonId.get(progress.lessonId());
            if (current == null || progress.lastLearnAt().isAfter(current.lastLearnAt())) {
                progressByLessonId.put(progress.lessonId(), progress);
            }
            if (recent == null || progress.lastLearnAt().isAfter(recent.lastLearnAt())) {
                recent = progress;
            }
        }

        int learnedLessonCount = 0;
        for (CourseLessonRecord lesson : lessons) {
            CourseLearningProgressRecord progress = progressByLessonId.get(lesson.id());
            int percent = progress == null ? 0 : Math.min(Math.max(progress.effectiveCoveragePercent(), 0), 100);
            if (isCompleted(lesson, percent)) {
                learnedLessonCount += 1;
            }
        }
        double overallProgressPercentDecimal = overallCourseProgressPercentDecimal(lessons, progressByLessonId, learnedLessonCount);
        int overallProgressPercent = Math.min(100, Math.round((float) overallProgressPercentDecimal));
        return new ProgressSnapshot(
                progressByLessonId,
                learnedLessonCount,
                overallProgressPercent,
                overallProgressPercentDecimal,
                recent == null ? null : recent.lessonId(),
                recent == null ? null : recent.lastLearnAt()
        );
    }

    private double exactLessonCoveragePercent(CourseLessonRecord lesson, CourseLearningProgressRecord progress) {
        if (progress == null) {
            return 0;
        }
        if (requiresCoverageTracking(lesson) && lesson.durationSec() > 0) {
            return Math.min(100, (Math.max(progress.watchedSeconds(), 0) * 100.0) / lesson.durationSec());
        }
        return Math.min(Math.max(progress.effectiveCoveragePercent(), 0), 100);
    }

    private double overallCourseProgressPercentDecimal(
            List<CourseLessonRecord> lessons,
            Map<Long, CourseLearningProgressRecord> progressByLessonId,
            int learnedLessonCount
    ) {
        long totalDurationSec = 0;
        long learnedDurationSec = 0;
        for (CourseLessonRecord lesson : lessons) {
            int durationSec = Math.max(lesson.durationSec(), 0);
            if (durationSec <= 0) {
                continue;
            }
            totalDurationSec += durationSec;
            learnedDurationSec += Math.min(durationSec, effectiveLessonLearnedSeconds(lesson, progressByLessonId.get(lesson.id())));
        }
        if (totalDurationSec <= 0) {
            return lessons.isEmpty()
                    ? 0
                    : truncateOneDecimal(Math.min(100, (learnedLessonCount * 100.0) / lessons.size()));
        }
        double progressPercentDecimal = truncateOneDecimal(Math.min(100, (learnedDurationSec * 100.0) / totalDurationSec));
        return progressPercentDecimal >= REQUIRED_COVERAGE_PERCENT ? 100 : progressPercentDecimal;
    }

    private int effectiveLessonLearnedSeconds(CourseLessonRecord lesson, CourseLearningProgressRecord progress) {
        if (progress == null) {
            return 0;
        }
        int durationSec = Math.max(lesson.durationSec(), 0);
        if (durationSec <= 0) {
            return 0;
        }
        int learnedSeconds = Math.max(progress.watchedSeconds(), progress.effectiveLastPositionSec());
        return Math.min(durationSec, Math.max(learnedSeconds, 0));
    }

    private int displayProgressPercent(CourseLessonRecord lesson, int progressPercent) {
        int safePercent = Math.min(Math.max(progressPercent, 0), 100);
        return shouldAutoCompleteCoverage(lesson, safePercent) ? 100 : safePercent;
    }

    private double displayProgressPercentDecimal(CourseLessonRecord lesson, double progressPercentDecimal) {
        double safePercent = Math.min(Math.max(progressPercentDecimal, 0), 100);
        return shouldAutoCompleteCoverage(lesson, safePercent) ? 100 : safePercent;
    }

    private boolean shouldAutoCompleteCoverage(CourseLessonRecord lesson, double progressPercent) {
        return requiresCoverageTracking(lesson) && progressPercent >= requiredCoveragePercent(lesson);
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private double truncateOneDecimal(double value) {
        return Math.floor(value * 10.0) / 10.0;
    }

    private int effectiveResumePosition(CourseLessonRecord lesson, CourseLearningProgressRecord progress) {
        if (progress == null) {
            return 0;
        }
        return progress.effectiveLastPositionSec();
    }

    private boolean isLessonUnlocked(List<CourseLessonRecord> lessons, Map<Long, CourseLearningProgressRecord> progressByLessonId, long lessonId) {
        int index = findLessonIndex(lessons, lessonId);
        if (index <= 0) {
            return true;
        }
        CourseLessonRecord previousLesson = lessons.get(index - 1);
        CourseLearningProgressRecord previousProgress = progressByLessonId.get(previousLesson.id());
        int previousPercent = previousProgress == null ? 0 : previousProgress.effectiveCoveragePercent();
        return isCompleted(previousLesson, previousPercent);
    }

    private boolean isCompleted(CourseLessonRecord lesson, int progressPercent) {
        return progressPercent >= requiredCoveragePercent(lesson);
    }

    private int requiredCoveragePercent(CourseLessonRecord lesson) {
        return requiresCoverageTracking(lesson) ? REQUIRED_COVERAGE_PERCENT : 100;
    }

    private boolean requiresCoverageTracking(CourseLessonRecord lesson) {
        return "VIDEO".equalsIgnoreCase(lesson.lessonType()) || "AUDIO".equalsIgnoreCase(lesson.lessonType());
    }

    private Map<Long, List<CourseLessonRecord>> groupLessons(List<CourseLessonRecord> lessons) {
        Map<Long, List<CourseLessonRecord>> grouped = new LinkedHashMap<>();
        for (CourseLessonRecord lesson : lessons) {
            grouped.computeIfAbsent(lesson.courseId(), key -> new ArrayList<>()).add(lesson);
        }
        return grouped;
    }

    private int findLessonIndex(List<CourseLessonRecord> lessons, long lessonId) {
        for (int i = 0; i < lessons.size(); i++) {
            if (lessons.get(i).id() == lessonId) {
                return i;
            }
        }
        throw AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在或未启用");
    }

    private int clamp(int value, int min, int max) {
        return Math.min(Math.max(value, min), max);
    }

    private record WatchRange(int start, int end) {
    }

    private record ProgressState(
            int lastPositionSec,
            int watchedSeconds,
            int coveragePercent,
            double coveragePercentDecimal,
            int durationSec,
            List<WatchRange> ranges
    ) {
    }

    private record ProgressSnapshot(
            Map<Long, CourseLearningProgressRecord> progressByLessonId,
            int learnedLessonCount,
            int overallProgressPercent,
            double overallProgressPercentDecimal,
            Long recentLessonId,
            LocalDateTime lastLearnAt
    ) {
    }
}
