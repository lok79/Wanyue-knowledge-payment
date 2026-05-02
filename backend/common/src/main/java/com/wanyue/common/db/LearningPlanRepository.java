package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class LearningPlanRepository {
    private final JdbcTemplate jdbcTemplate;

    public LearningPlanRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<LearningPlanSettingsRecord> findSettings(long userId) {
        List<LearningPlanSettingsRecord> rows = jdbcTemplate.query("""
                        select id, user_id, weekly_target_minutes, reminder_enabled, reminder_time, created_at, updated_at
                        from user_learning_plan
                        where user_id = ?
                        limit 1
                        """,
                this::mapSettings,
                userId
        );
        return rows.stream().findFirst();
    }

    public void upsertSettings(long userId, int weeklyTargetMinutes, boolean reminderEnabled, String reminderTime) {
        jdbcTemplate.update("""
                        insert into user_learning_plan(user_id, weekly_target_minutes, reminder_enabled, reminder_time, created_at, updated_at)
                        values (?, ?, ?, ?, current_timestamp, current_timestamp)
                        on duplicate key update
                            weekly_target_minutes = values(weekly_target_minutes),
                            reminder_enabled = values(reminder_enabled),
                            reminder_time = values(reminder_time),
                            updated_at = current_timestamp
                        """,
                userId,
                weeklyTargetMinutes,
                reminderEnabled ? 1 : 0,
                reminderTime
        );
    }

    public boolean isQueued(long userId, long courseId) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_learning_queue
                        where user_id = ?
                          and course_id = ?
                          and deleted = 0
                        """,
                Integer.class,
                userId,
                courseId
        );
        return count != null && count > 0;
    }

    public void addQueue(long userId, long courseId) {
        jdbcTemplate.update("""
                        insert into user_learning_queue(user_id, course_id, created_at, updated_at, deleted, deleted_at)
                        values (?, ?, current_timestamp, current_timestamp, 0, null)
                        on duplicate key update
                            deleted = 0,
                            deleted_at = null,
                            created_at = current_timestamp,
                            updated_at = current_timestamp
                        """,
                userId,
                courseId
        );
    }

    public void removeQueue(long userId, long courseId) {
        jdbcTemplate.update("""
                        update user_learning_queue
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where user_id = ?
                          and course_id = ?
                          and deleted = 0
                        """,
                userId,
                courseId
        );
    }

    public void pinQueue(long userId, long courseId) {
        Timestamp queueHeadCreatedAt = jdbcTemplate.queryForObject("""
                        select min(created_at)
                        from user_learning_queue
                        where user_id = ?
                          and deleted = 0
                        """,
                Timestamp.class,
                userId
        );
        Timestamp newHeadCreatedAt = queueHeadCreatedAt == null
                ? Timestamp.valueOf(java.time.LocalDateTime.now())
                : Timestamp.valueOf(queueHeadCreatedAt.toLocalDateTime().minusSeconds(1));
        jdbcTemplate.update("""
                        update user_learning_queue
                        set created_at = ?,
                            updated_at = current_timestamp
                        where user_id = ?
                          and course_id = ?
                          and deleted = 0
                        """,
                newHeadCreatedAt,
                userId,
                courseId
        );
    }

    public Optional<Long> findFocusCourseId(long userId) {
        List<Long> rows = jdbcTemplate.query("""
                        select course_id
                        from user_learning_focus
                        where user_id = ?
                        limit 1
                        """,
                (rs, rowNum) -> rs.getLong("course_id"),
                userId
        );
        return rows.stream().findFirst();
    }

    public void upsertFocusCourse(long userId, long courseId) {
        jdbcTemplate.update("""
                        insert into user_learning_focus(user_id, course_id, created_at, updated_at)
                        values (?, ?, current_timestamp, current_timestamp)
                        on duplicate key update
                            course_id = values(course_id),
                            updated_at = current_timestamp
                        """,
                userId,
                courseId
        );
    }

    public void clearFocusCourse(long userId) {
        jdbcTemplate.update("""
                        delete from user_learning_focus
                        where user_id = ?
                        """,
                userId
        );
    }

    public void clearFocusCourseIfMatches(long userId, long courseId) {
        jdbcTemplate.update("""
                        delete from user_learning_focus
                        where user_id = ?
                          and course_id = ?
                        """,
                userId,
                courseId
        );
    }

    public List<LearningQueueRecord> findQueue(long userId, int limit) {
        return jdbcTemplate.query("""
                        select id, user_id, course_id, created_at, updated_at
                        from user_learning_queue
                        where user_id = ?
                          and deleted = 0
                        order by created_at asc, id asc
                        limit ?
                        """,
                this::mapQueue,
                userId,
                limit
        );
    }

    public long countQueue(long userId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_learning_queue
                        where user_id = ?
                          and deleted = 0
                        """,
                Long.class,
                userId
        );
        return total == null ? 0L : total;
    }

    private LearningPlanSettingsRecord mapSettings(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new LearningPlanSettingsRecord(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getInt("weekly_target_minutes"),
                rs.getInt("reminder_enabled") == 1,
                rs.getString("reminder_time"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private LearningQueueRecord mapQueue(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp createdAt = rs.getTimestamp("created_at");
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        return new LearningQueueRecord(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getLong("course_id"),
                createdAt == null ? null : createdAt.toLocalDateTime(),
                updatedAt == null ? null : updatedAt.toLocalDateTime()
        );
    }
}
