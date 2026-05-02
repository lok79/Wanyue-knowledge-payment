package com.wanyue.common.service;

import com.wanyue.common.db.CourseOverviewRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.LearningPlanRepository;
import com.wanyue.common.db.LearningQueueRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

@Service
public class LearningPlanFlowService {
    private static final int MAX_QUEUE_SCAN_SIZE = 20;

    private final LearningPlanRepository learningPlanRepository;
    private final CourseRepository courseRepository;

    public LearningPlanFlowService(
            LearningPlanRepository learningPlanRepository,
            CourseRepository courseRepository
    ) {
        this.learningPlanRepository = learningPlanRepository;
        this.courseRepository = courseRepository;
    }

    public Optional<Long> getFocusCourseId(long userId) {
        return learningPlanRepository.findFocusCourseId(userId)
                .filter(courseId -> isCourseAccessible(userId, courseId));
    }

    public boolean isFocusCourse(long userId, long courseId) {
        return getFocusCourseId(userId).map(id -> id == courseId).orElse(false);
    }

    @Transactional
    public void onCourseLearned(long userId, long courseId) {
        Optional<Long> previousFocus = learningPlanRepository.findFocusCourseId(userId)
                .filter(id -> isCourseAccessible(userId, id));
        boolean fromQueue = learningPlanRepository.isQueued(userId, courseId);
        if (fromQueue && previousFocus.isPresent() && previousFocus.get() != courseId) {
            long previousCourseId = previousFocus.get();
            if (isCourseAccessible(userId, previousCourseId)) {
                learningPlanRepository.addQueue(userId, previousCourseId);
            }
        }
        learningPlanRepository.removeQueue(userId, courseId);
        learningPlanRepository.upsertFocusCourse(userId, courseId);
    }

    @Transactional
    public void onCoursesAccessRevoked(long userId, List<Long> revokedCourseIds) {
        if (revokedCourseIds == null || revokedCourseIds.isEmpty()) {
            return;
        }
        LinkedHashSet<Long> deduplicated = new LinkedHashSet<>(revokedCourseIds);
        Long focusCourseId = learningPlanRepository.findFocusCourseId(userId).orElse(null);
        boolean focusRemoved = false;
        for (Long courseId : deduplicated) {
            if (courseId == null || courseId <= 0) {
                continue;
            }
            if (isCourseAccessible(userId, courseId)) {
                continue;
            }
            learningPlanRepository.removeQueue(userId, courseId);
            if (focusCourseId != null && focusCourseId == courseId) {
                learningPlanRepository.clearFocusCourseIfMatches(userId, courseId);
                focusRemoved = true;
            }
        }
        if (focusRemoved) {
            promoteQueueHeadToFocus(userId);
        }
    }

    @Transactional
    public void normalizeFocus(long userId) {
        Optional<Long> focusCourseId = learningPlanRepository.findFocusCourseId(userId);
        if (focusCourseId.isEmpty()) {
            return;
        }
        if (isCourseAccessible(userId, focusCourseId.get())) {
            learningPlanRepository.removeQueue(userId, focusCourseId.get());
            return;
        }
        learningPlanRepository.clearFocusCourseIfMatches(userId, focusCourseId.get());
        promoteQueueHeadToFocus(userId);
    }

    private void promoteQueueHeadToFocus(long userId) {
        List<LearningQueueRecord> queue = learningPlanRepository.findQueue(userId, MAX_QUEUE_SCAN_SIZE);
        for (LearningQueueRecord item : queue) {
            learningPlanRepository.removeQueue(userId, item.courseId());
            if (isCourseAccessible(userId, item.courseId())) {
                learningPlanRepository.upsertFocusCourse(userId, item.courseId());
                return;
            }
        }
    }

    private boolean isCourseAccessible(long userId, long courseId) {
        CourseOverviewRecord course = courseRepository.findPublishedById(courseId).orElse(null);
        if (course == null) {
            return false;
        }
        if (course.priceCent() <= 0 || "FREE".equalsIgnoreCase(course.payType())) {
            return true;
        }
        return courseRepository.hasCourseAccess(userId, courseId);
    }
}
