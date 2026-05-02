package com.wanyue.common.service;

import com.wanyue.common.db.CertificateRepository;
import com.wanyue.common.db.CourseLearningProgressRecord;
import com.wanyue.common.db.CourseLessonRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.LearnRepository;
import com.wanyue.common.dto.LearnDtos;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CertificateService {
    private static final int REQUIRED_COVERAGE_PERCENT = 85;

    private final CertificateRepository certificateRepository;
    private final CourseRepository courseRepository;
    private final LearnRepository learnRepository;

    public CertificateService(
            CertificateRepository certificateRepository,
            CourseRepository courseRepository,
            LearnRepository learnRepository
    ) {
        this.certificateRepository = certificateRepository;
        this.courseRepository = courseRepository;
        this.learnRepository = learnRepository;
    }

    @Transactional
    public LearnDtos.CertificateItem tryIssueCertificate(long userId, long courseId) {
        var existing = certificateRepository.findViewByUserAndCourse(userId, courseId).orElse(null);
        if (existing != null) {
            return toItem(existing);
        }

        List<CourseLessonRecord> lessons = courseRepository.findLessonsByCourseId(courseId).stream()
                .filter(item -> item.status() == 1)
                .toList();
        if (lessons.isEmpty()) {
            return null;
        }

        Map<Long, CourseLearningProgressRecord> progressByLessonId = latestProgressByLesson(
                learnRepository.findProgressByCourseId(userId, courseId)
        );
        boolean allCompleted = lessons.stream()
                .allMatch(lesson -> isCompleted(lesson, progressByLessonId.get(lesson.id())));
        if (!allCompleted) {
            return null;
        }

        LocalDateTime completedAt = LocalDateTime.now();
        try {
            long certificateId = certificateRepository.insert(
                    userId,
                    courseId,
                    certificateRepository.generateUniqueCertificateNo(),
                    completedAt
            );
            return certificateRepository.findViewByIdAndUser(certificateId, userId)
                    .map(this::toItem)
                    .orElse(null);
        } catch (DuplicateKeyException duplicateKeyException) {
            return certificateRepository.findViewByUserAndCourse(userId, courseId)
                    .map(this::toItem)
                    .orElse(null);
        }
    }

    public LearnDtos.CertificateListResponse getMyCertificates(long userId) {
        List<LearnDtos.CertificateItem> list = certificateRepository.listByUser(userId).stream()
                .map(this::toItem)
                .toList();
        return new LearnDtos.CertificateListResponse(list);
    }

    public LearnDtos.CertificateItem getCertificate(long userId, long certificateId) {
        return certificateRepository.findViewByIdAndUser(certificateId, userId)
                .map(this::toItem)
                .orElse(null);
    }

    private Map<Long, CourseLearningProgressRecord> latestProgressByLesson(List<CourseLearningProgressRecord> progressList) {
        Map<Long, CourseLearningProgressRecord> progressByLessonId = new LinkedHashMap<>();
        for (CourseLearningProgressRecord progress : progressList) {
            CourseLearningProgressRecord current = progressByLessonId.get(progress.lessonId());
            if (current == null || progress.lastLearnAt().isAfter(current.lastLearnAt())) {
                progressByLessonId.put(progress.lessonId(), progress);
            }
        }
        return progressByLessonId;
    }

    private boolean isCompleted(CourseLessonRecord lesson, CourseLearningProgressRecord progress) {
        if (progress == null) {
            return false;
        }
        int requiredPercent = requiresCoverageTracking(lesson) ? REQUIRED_COVERAGE_PERCENT : 100;
        return progress.effectiveCoveragePercent() >= requiredPercent;
    }

    private boolean requiresCoverageTracking(CourseLessonRecord lesson) {
        return "VIDEO".equalsIgnoreCase(lesson.lessonType()) || "AUDIO".equalsIgnoreCase(lesson.lessonType());
    }

    private LearnDtos.CertificateItem toItem(CertificateRepository.CertificateViewRow row) {
        return new LearnDtos.CertificateItem(
                row.id(),
                row.courseId(),
                row.courseTitle(),
                row.courseCoverUrl(),
                row.certificateNo(),
                row.completedAt(),
                row.userName(),
                row.teacherName()
        );
    }
}
