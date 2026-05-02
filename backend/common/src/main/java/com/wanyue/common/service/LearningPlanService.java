package com.wanyue.common.service;

import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.CheckinRepository;
import com.wanyue.common.db.CourseOverviewRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.LearnRepository;
import com.wanyue.common.db.LearningPlanRepository;
import com.wanyue.common.db.LearningPlanSettingsRecord;
import com.wanyue.common.db.LearningQueueRecord;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.LearnDtos;
import com.wanyue.common.dto.PlanDtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LearningPlanService {
    private static final int DEFAULT_WEEKLY_TARGET_MINUTES = 180;
    private static final String DEFAULT_REMINDER_TIME = "20:00";
    private static final int MAX_QUEUE_SIZE = 20;
    private static final int TODAY_PLAN_LIMIT = 3;

    private final LearningPlanRepository learningPlanRepository;
    private final CourseRepository courseRepository;
    private final LearnRepository learnRepository;
    private final UserRepository userRepository;
    private final CheckinRepository checkinRepository;
    private final LearnService learnService;
    private final LearningPlanFlowService learningPlanFlowService;

    public LearningPlanService(
            LearningPlanRepository learningPlanRepository,
            CourseRepository courseRepository,
            LearnRepository learnRepository,
            UserRepository userRepository,
            CheckinRepository checkinRepository,
            LearnService learnService,
            LearningPlanFlowService learningPlanFlowService
    ) {
        this.learningPlanRepository = learningPlanRepository;
        this.courseRepository = courseRepository;
        this.learnRepository = learnRepository;
        this.userRepository = userRepository;
        this.checkinRepository = checkinRepository;
        this.learnService = learnService;
        this.learningPlanFlowService = learningPlanFlowService;
    }

    public PlanDtos.LearningPlanOverviewResponse getOverview(long userId) {
        requireActiveUser(userId);
        learningPlanFlowService.normalizeFocus(userId);
        LearningPlanSettingsRecord settings = learningPlanRepository.findSettings(userId)
                .orElseGet(() -> defaultSettings(userId));

        List<LearningQueueRecord> queueRecords = learningPlanRepository.findQueue(userId, MAX_QUEUE_SIZE);
        Map<Long, CourseOverviewRecord> queueCourseMap = courseRepository.findPublishedByIds(queueRecords.stream()
                        .map(LearningQueueRecord::courseId)
                        .distinct()
                        .toList())
                .stream()
                .collect(Collectors.toMap(CourseOverviewRecord::id, item -> item, (left, right) -> left, LinkedHashMap::new));

        Map<Long, LearnDtos.MyCourseItem> myCourseMap = learnService.getMyCourses(userId).list().stream()
                .collect(Collectors.toMap(LearnDtos.MyCourseItem::courseId, item -> item, (left, right) -> left, LinkedHashMap::new));
        Long focusCourseId = learningPlanFlowService.getFocusCourseId(userId).orElse(null);
        PlanDtos.PlanCourseItem focusCourse = focusCourseId == null
                ? null
                : toPlanCourseItemFromMyCourse(myCourseMap.get(focusCourseId), "最近学习");

        List<PlanDtos.PlanCourseItem> queueItems = queueRecords.stream()
                .filter(record -> focusCourseId == null || record.courseId() != focusCourseId)
                .map(record -> toPlanCourseItem(
                        record,
                        queueCourseMap.get(record.courseId()),
                        myCourseMap.get(record.courseId()),
                        "稍后学队列"
                ))
                .filter(Objects::nonNull)
                .toList();

        List<PlanDtos.PlanCourseItem> todayPlan = buildTodayPlan(queueItems, myCourseMap, focusCourseId);

        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        int weekLearnedMinutes = checkinRepository.sumLearnSecondsBetween(userId, weekStart, weekEnd) / 60;
        int todayLearnMinutes = checkinRepository.findLearnSecondsByDate(userId, today) / 60;
        int remainingMinutes = Math.max(0, settings.weeklyTargetMinutes() - weekLearnedMinutes);
        int remainingDays = Math.max(1, (int) (weekEnd.toEpochDay() - today.toEpochDay()) + 1);
        int todaySuggestedMinutes = remainingMinutes <= 0
                ? 0
                : Math.min(remainingMinutes, Math.max(15, (int) Math.ceil(remainingMinutes / (double) remainingDays)));
        int weeklyProgressPercent = settings.weeklyTargetMinutes() <= 0
                ? 0
                : Math.min(100, (int) Math.round((weekLearnedMinutes * 100d) / settings.weeklyTargetMinutes()));

        return new PlanDtos.LearningPlanOverviewResponse(
                settings.weeklyTargetMinutes(),
                weekLearnedMinutes,
                todayLearnMinutes,
                todaySuggestedMinutes,
                weeklyProgressPercent,
                remainingMinutes,
                remainingDays,
                settings.reminderEnabled(),
                settings.reminderTime(),
                learningPlanRepository.countQueue(userId),
                todayPlan,
                queueItems,
                focusCourse
        );
    }

    @Transactional
    public PlanDtos.LearningPlanOverviewResponse updateSettings(long userId, PlanDtos.PlanSettingsUpdateRequest request) {
        requireActiveUser(userId);
        learningPlanRepository.upsertSettings(
                userId,
                request.weeklyTargetMinutes(),
                request.reminderEnabled(),
                request.reminderTime().trim()
        );
        return getOverview(userId);
    }

    public boolean isQueued(long userId, long courseId) {
        requireActiveUser(userId);
        return learningPlanRepository.isQueued(userId, courseId);
    }

    @Transactional
    public boolean addQueue(long userId, long courseId) {
        requireActiveUser(userId);
        CourseOverviewRecord course = requirePublishedCourse(courseId);
        if (learningPlanFlowService.isFocusCourse(userId, courseId)) {
            throw AppException.badRequest(ErrorCodes.COURSE_STATUS_INVALID, "最近学习课程无需加入稍后学");
        }
        if (!isOwned(userId, course)) {
            throw AppException.forbidden(ErrorCodes.FORBIDDEN, "购买课程后才能加入稍后学");
        }
        ensureCourseAddedToMyCourses(userId, course);
        learningPlanRepository.addQueue(userId, courseId);
        return true;
    }

    @Transactional
    public boolean removeQueue(long userId, long courseId) {
        requireActiveUser(userId);
        learningPlanRepository.removeQueue(userId, courseId);
        return false;
    }

    @Transactional
    public void pinQueue(long userId, long courseId) {
        requireActiveUser(userId);
        if (!learningPlanRepository.isQueued(userId, courseId)) {
            throw AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "该课程不在稍后学队列中");
        }
        learningPlanRepository.pinQueue(userId, courseId);
    }

    private List<PlanDtos.PlanCourseItem> buildTodayPlan(
            List<PlanDtos.PlanCourseItem> queueItems,
            Map<Long, LearnDtos.MyCourseItem> myCourseMap,
            Long focusCourseId
    ) {
        List<PlanDtos.PlanCourseItem> result = new ArrayList<>();
        Set<Long> addedCourseIds = new HashSet<>();

        List<LearnDtos.MyCourseItem> supplement = myCourseMap.values().stream()
                .filter(item -> focusCourseId == null || item.courseId() != focusCourseId)
                .sorted(Comparator
                        .comparing((LearnDtos.MyCourseItem item) -> item.lastLearnAt() == null ? LocalDateTime.MIN : item.lastLearnAt())
                        .reversed()
                        .thenComparing(item -> item.overallProgressPercentDecimal(), Comparator.reverseOrder()))
                .toList();

        for (LearnDtos.MyCourseItem item : supplement) {
            if (result.size() >= TODAY_PLAN_LIMIT) {
                break;
            }
            if (focusCourseId != null && item.courseId() == focusCourseId) {
                continue;
            }
            if (addedCourseIds.contains(item.courseId())) {
                continue;
            }
            result.add(new PlanDtos.PlanCourseItem(
                    item.courseId(),
                    0L,
                    item.title(),
                    item.coverUrl(),
                    item.teacherName(),
                    item.contentForm(),
                    true,
                    item.lessonCount(),
                    item.learnedLessonCount(),
                    item.overallProgressPercent(),
                    item.overallProgressPercentDecimal(),
                    item.continueLessonId(),
                    item.continueLessonTitle(),
                    item.lastLearnAt(),
                    null,
                    "继续学习"
            ));
            addedCourseIds.add(item.courseId());
        }

        for (PlanDtos.PlanCourseItem item : queueItems) {
            if (result.size() >= TODAY_PLAN_LIMIT) {
                break;
            }
            if (addedCourseIds.contains(item.courseId())) {
                continue;
            }
            result.add(item);
            addedCourseIds.add(item.courseId());
        }
        return result;
    }

    private PlanDtos.PlanCourseItem toPlanCourseItem(
            LearningQueueRecord record,
            CourseOverviewRecord course,
            LearnDtos.MyCourseItem myCourse,
            String sourceLabel
    ) {
        if (course == null) {
            return null;
        }
        if (myCourse != null) {
            return new PlanDtos.PlanCourseItem(
                    myCourse.courseId(),
                    course.teacherId(),
                    myCourse.title(),
                    myCourse.coverUrl(),
                    myCourse.teacherName(),
                    myCourse.contentForm(),
                    true,
                    myCourse.lessonCount(),
                    myCourse.learnedLessonCount(),
                    myCourse.overallProgressPercent(),
                    myCourse.overallProgressPercentDecimal(),
                    myCourse.continueLessonId(),
                    myCourse.continueLessonTitle(),
                    myCourse.lastLearnAt(),
                    record.createdAt(),
                    sourceLabel
            );
        }
        return new PlanDtos.PlanCourseItem(
                course.id(),
                course.teacherId(),
                course.title(),
                course.coverUrl(),
                course.teacherName(),
                course.contentForm(),
                isOwned(record.userId(), course),
                course.lessonCount(),
                0,
                0,
                0,
                null,
                null,
                null,
                record.createdAt(),
                sourceLabel
        );
    }

    private PlanDtos.PlanCourseItem toPlanCourseItemFromMyCourse(
            LearnDtos.MyCourseItem myCourse,
            String sourceLabel
    ) {
        if (myCourse == null) {
            return null;
        }
        return new PlanDtos.PlanCourseItem(
                myCourse.courseId(),
                0L,
                myCourse.title(),
                myCourse.coverUrl(),
                myCourse.teacherName(),
                myCourse.contentForm(),
                true,
                myCourse.lessonCount(),
                myCourse.learnedLessonCount(),
                myCourse.overallProgressPercent(),
                myCourse.overallProgressPercentDecimal(),
                myCourse.continueLessonId(),
                myCourse.continueLessonTitle(),
                myCourse.lastLearnAt(),
                null,
                sourceLabel
        );
    }

    private boolean isOwned(long userId, CourseOverviewRecord course) {
        if (isFreeCourse(course)) {
            return true;
        }
        return courseRepository.hasCourseAccess(userId, course.id());
    }

    private void ensureCourseAddedToMyCourses(long userId, CourseOverviewRecord course) {
        if (!isFreeCourse(course) || courseRepository.hasCourseAccess(userId, course.id())) {
            return;
        }
        learnRepository.ensureCourseAccess(userId, course.id());
    }

    private boolean isFreeCourse(CourseOverviewRecord course) {
        return course.priceCent() <= 0 || "FREE".equalsIgnoreCase(course.payType());
    }

    private CourseOverviewRecord requirePublishedCourse(long courseId) {
        return courseRepository.findPublishedById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在或暂不可加入稍后学"));
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private LearningPlanSettingsRecord defaultSettings(long userId) {
        return new LearningPlanSettingsRecord(
                0L,
                userId,
                DEFAULT_WEEKLY_TARGET_MINUTES,
                false,
                DEFAULT_REMINDER_TIME,
                null,
                null
        );
    }
}
