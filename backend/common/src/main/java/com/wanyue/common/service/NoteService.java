package com.wanyue.common.service;

import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.CourseLessonRecord;
import com.wanyue.common.db.CourseOverviewRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.NoteRepository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.NoteDtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NoteService {
    private static final int MAX_PAGE_SIZE = 50;

    private final NoteRepository noteRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;

    public NoteService(NoteRepository noteRepository, CourseRepository courseRepository, UserRepository userRepository) {
        this.noteRepository = noteRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public NoteDtos.NoteItem create(long userId, NoteDtos.NoteCreateRequest request) {
        requireActiveUser(userId);
        CourseLessonRecord lesson = requireAccessibleLesson(userId, request.courseId(), request.lessonId());
        int timestampSec = normalizeTimestampSec(lesson, request.timestampSec());
        String content = normalizeContent(request.content(), true);
        long noteId = noteRepository.insert(userId, request.courseId(), request.lessonId(), timestampSec, content, request.isPublic());
        return toItem(requireNote(noteId));
    }

    @Transactional
    public NoteDtos.NoteItem update(long userId, long noteId, NoteDtos.NoteUpdateRequest request) {
        requireActiveUser(userId);
        NoteRepository.NoteRow row = requireOwnedNote(userId, noteId);
        String content = request.content() == null ? null : normalizeContent(request.content(), false);
        noteRepository.update(noteId, userId, content, request.isPublic());
        return toItem(requireNote(row.id()));
    }

    @Transactional
    public void delete(long userId, long noteId) {
        requireActiveUser(userId);
        requireOwnedNote(userId, noteId);
        noteRepository.softDelete(noteId, userId);
    }

    public NoteDtos.NoteListResponse getMyNotesByLesson(long userId, long lessonId) {
        requireActiveUser(userId);
        CourseLessonRecord lesson = courseRepository.findActiveLessonById(lessonId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在或未启用"));
        requireAccessibleCourse(userId, lesson.courseId());
        List<NoteDtos.NoteItem> list = noteRepository.listByUserAndLesson(userId, lessonId).stream()
                .map(this::toItem)
                .toList();
        return new NoteDtos.NoteListResponse(list, list.size(), 1, list.size());
    }

    public NoteDtos.NoteListResponse getPublicNotesByLesson(long userId, long lessonId, int page, int pageSize) {
        requireActiveUser(userId);
        CourseLessonRecord lesson = courseRepository.findActiveLessonById(lessonId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在或未启用"));
        requireAccessibleCourse(userId, lesson.courseId());
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        int offset = (safePage - 1) * safePageSize;
        List<NoteDtos.NoteItem> list = noteRepository.listPublicByLesson(lessonId, offset, safePageSize).stream()
                .map(this::toItem)
                .toList();
        long total = noteRepository.countPublicByLesson(lessonId);
        return new NoteDtos.NoteListResponse(list, total, safePage, safePageSize);
    }

    public NoteDtos.NoteListResponse getMyNotesByCourse(long userId, long courseId, int page, int pageSize) {
        requireActiveUser(userId);
        requireAccessibleCourse(userId, courseId);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        int offset = (safePage - 1) * safePageSize;
        List<NoteDtos.NoteItem> list = noteRepository.listByUserAndCourse(userId, courseId, offset, safePageSize).stream()
                .map(this::toItem)
                .toList();
        long total = noteRepository.countByUserAndCourse(userId, courseId);
        return new NoteDtos.NoteListResponse(list, total, safePage, safePageSize);
    }

    private NoteRepository.NoteRow requireOwnedNote(long userId, long noteId) {
        NoteRepository.NoteRow row = requireNote(noteId);
        if (row.userId() != userId) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "你无权操作这条笔记");
        }
        requireAccessibleCourse(userId, row.courseId());
        return row;
    }

    private NoteRepository.NoteRow requireNote(long noteId) {
        NoteRepository.NoteRow row = noteRepository.findById(noteId);
        if (row == null) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "笔记不存在");
        }
        return row;
    }

    private CourseLessonRecord requireAccessibleLesson(long userId, long courseId, long lessonId) {
        CourseLessonRecord lesson = courseRepository.findLessonById(courseId, lessonId)
                .filter(item -> item.status() == 1)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_LESSON_NOT_FOUND, "课时不存在或未启用"));
        requireAccessibleCourse(userId, courseId);
        return lesson;
    }

    private CourseOverviewRecord requireAccessibleCourse(long userId, long courseId) {
        CourseOverviewRecord course = courseRepository.findCourseById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.COURSE_NOT_FOUND, "课程不存在"));
        if (course.status() != 2) {
            throw AppException.forbidden(ErrorCodes.LEARN_ACCESS_DENIED, "课程尚未上架，暂不可学习");
        }
        if (course.priceCent() <= 0 || "FREE".equalsIgnoreCase(course.payType()) || courseRepository.hasCourseAccess(userId, courseId)) {
            return course;
        }
        throw AppException.forbidden(ErrorCodes.LEARN_ACCESS_DENIED, "当前课程未开通学习权限");
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private int normalizeTimestampSec(CourseLessonRecord lesson, int requestedTimestampSec) {
        if ("TEXT".equalsIgnoreCase(lesson.lessonType())) {
            return 0;
        }
        int safeValue = Math.max(requestedTimestampSec, 0);
        if (lesson.durationSec() > 0) {
            return Math.min(safeValue, lesson.durationSec());
        }
        return safeValue;
    }

    private String normalizeContent(String content, boolean required) {
        String normalized = content == null ? "" : content.trim();
        if (normalized.isEmpty()) {
            if (required) {
                throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, "笔记内容不能为空");
            }
            throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, "笔记内容不能为空");
        }
        if (normalized.length() > 2000) {
            throw AppException.badRequest(ErrorCodes.VALIDATION_FAILED, "笔记内容不能超过 2000 个字符");
        }
        return normalized;
    }

    private NoteDtos.NoteItem toItem(NoteRepository.NoteRow row) {
        return new NoteDtos.NoteItem(
                row.id(),
                row.userId(),
                row.nickname(),
                row.avatar(),
                row.courseId(),
                row.lessonId(),
                row.lessonTitle(),
                row.timestampSec(),
                row.content(),
                row.isPublic() == 1,
                row.createdAt(),
                row.updatedAt()
        );
    }
}
