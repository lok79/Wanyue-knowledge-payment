package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class LearnRepository {
    private final JdbcTemplate jdbcTemplate;

    public LearnRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<OwnedCourseRecord> findOwnedCourses(long userId) {
        return jdbcTemplate.query("""
                        select c.id as course_id,
                               c.title,
                               c.cover_url,
                               c.course_type,
                               c.content_form,
                               u.nickname as teacher_name,
                               coalesce(ls.lesson_count, 0) as lesson_count,
                               ca.order_id,
                               ca.bought_at
                        from course_access ca
                        join course c on c.id = ca.course_id and c.deleted = 0
                        join users u on u.id = c.teacher_id and u.deleted = 0
                        left join (
                            select course_id, count(1) as lesson_count
                            from course_lesson
                            where status = 1 and deleted = 0
                            group by course_id
                        ) ls on ls.course_id = c.id
                        where ca.user_id = ?
                          and ca.access_status = 1
                          and ca.deleted = 0
                        order by ca.bought_at desc, ca.id desc
                        """,
                (rs, rowNum) -> new OwnedCourseRecord(
                        rs.getLong("course_id"),
                        rs.getString("title"),
                        rs.getString("cover_url"),
                        rs.getString("course_type"),
                        rs.getString("content_form"),
                        rs.getString("teacher_name"),
                        rs.getInt("lesson_count"),
                        rs.getLong("order_id"),
                        rs.getTimestamp("bought_at").toLocalDateTime()
                ),
                userId
        );
    }

    public void ensureCourseAccess(long userId, long courseId) {
        jdbcTemplate.update("""
                        insert into course_access(
                            user_id,
                            course_id,
                            order_id,
                            access_status,
                            bought_at,
                            created_at,
                            updated_at,
                            deleted
                        )
                        values (?, ?, 0, 1, current_timestamp, current_timestamp, current_timestamp, 0)
                        on duplicate key update
                            access_status = 1,
                            updated_at = current_timestamp,
                            deleted = 0,
                            deleted_at = null
                        """,
                userId,
                courseId
        );
    }

    public List<CourseLearningProgressRecord> findProgressByCourseIds(long userId, List<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return Collections.emptyList();
        }
        String placeholders = String.join(", ", Collections.nCopies(courseIds.size(), "?"));
        Object[] args = new Object[courseIds.size() + 1];
        args[0] = userId;
        for (int i = 0; i < courseIds.size(); i++) {
            args[i + 1] = courseIds.get(i);
        }
        return jdbcTemplate.query("""
                        select id, user_id, course_id, lesson_id, progress_sec, progress_percent,
                               last_position_sec, watched_seconds, coverage_percent, watched_ranges,
                               last_learn_at, created_at, updated_at
                        from course_learning_progress
                        where user_id = ?
                          and deleted = 0
                          and course_id in (%s)
                        order by last_learn_at desc, id desc
                        """.formatted(placeholders),
                this::mapProgress,
                args
        );
    }

    public List<CourseLearningProgressRecord> findProgressByCourseId(long userId, long courseId) {
        return jdbcTemplate.query("""
                        select id, user_id, course_id, lesson_id, progress_sec, progress_percent,
                               last_position_sec, watched_seconds, coverage_percent, watched_ranges,
                               last_learn_at, created_at, updated_at
                        from course_learning_progress
                        where user_id = ?
                          and course_id = ?
                          and deleted = 0
                        order by last_learn_at desc, id desc
                        """,
                this::mapProgress,
                userId,
                courseId
        );
    }

    public Optional<CourseLearningProgressRecord> findProgressByUserAndLesson(long userId, long lessonId) {
        List<CourseLearningProgressRecord> rows = jdbcTemplate.query("""
                        select id, user_id, course_id, lesson_id, progress_sec, progress_percent,
                               last_position_sec, watched_seconds, coverage_percent, watched_ranges,
                               last_learn_at, created_at, updated_at
                        from course_learning_progress
                        where user_id = ?
                          and lesson_id = ?
                          and deleted = 0
                        limit 1
                        """,
                this::mapProgress,
                userId,
                lessonId
        );
        return rows.stream().findFirst();
    }

    public boolean existsLessonProgress(long lessonId) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from course_learning_progress
                        where lesson_id = ?
                          and deleted = 0
                        """,
                Integer.class,
                lessonId
        );
        return count != null && count > 0;
    }

    public void saveOrUpdateProgress(
            long userId,
            long courseId,
            long lessonId,
            int progressSec,
            int progressPercent,
            int lastPositionSec,
            int watchedSeconds,
            int coveragePercent,
            String watchedRanges,
            LocalDateTime lastLearnAt
    ) {
        jdbcTemplate.update("""
                        insert into course_learning_progress(
                            user_id,
                            course_id,
                            lesson_id,
                            progress_sec,
                            progress_percent,
                            last_position_sec,
                            watched_seconds,
                            coverage_percent,
                            watched_ranges,
                            last_learn_at,
                            created_at,
                            updated_at,
                            deleted,
                            deleted_at
                        )
                        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp, current_timestamp, 0, null)
                        on duplicate key update
                            course_id = values(course_id),
                            progress_sec = values(progress_sec),
                            progress_percent = values(progress_percent),
                            last_position_sec = values(last_position_sec),
                            watched_seconds = values(watched_seconds),
                            coverage_percent = values(coverage_percent),
                            watched_ranges = values(watched_ranges),
                            last_learn_at = values(last_learn_at),
                            updated_at = current_timestamp,
                            deleted = 0,
                            deleted_at = null
                        """,
                userId,
                courseId,
                lessonId,
                progressSec,
                progressPercent,
                lastPositionSec,
                watchedSeconds,
                coveragePercent,
                watchedRanges,
                Timestamp.valueOf(lastLearnAt)
        );
    }

    private CourseLearningProgressRecord mapProgress(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new CourseLearningProgressRecord(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getLong("course_id"),
                rs.getLong("lesson_id"),
                rs.getInt("progress_sec"),
                rs.getInt("progress_percent"),
                rs.getInt("last_position_sec"),
                rs.getInt("watched_seconds"),
                rs.getInt("coverage_percent"),
                rs.getString("watched_ranges"),
                rs.getTimestamp("last_learn_at").toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
