package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class LearningReminderRepository {
    private final JdbcTemplate jdbcTemplate;

    public LearningReminderRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Long> findDueUserIdsAfter(String reminderTime, long afterUserId, int limit) {
        return jdbcTemplate.query("""
                        select p.user_id
                        from user_learning_plan p
                        join users u on u.id = p.user_id
                        where p.reminder_enabled = 1
                          and p.reminder_time = ?
                          and p.user_id > ?
                          and u.status = 1
                          and u.deleted = 0
                        order by p.user_id asc
                        limit ?
                        """,
                (rs, rowNum) -> rs.getLong("user_id"),
                reminderTime,
                afterUserId,
                limit
        );
    }

    public boolean createSendLogIfAbsent(long userId, LocalDate reminderDate, String reminderTime) {
        int rows = jdbcTemplate.update("""
                        insert ignore into learning_reminder_send_log(
                            user_id,
                            reminder_date,
                            reminder_time,
                            status,
                            created_at,
                            updated_at
                        )
                        values (?, ?, ?, 0, current_timestamp, current_timestamp)
                        """,
                userId,
                reminderDate,
                reminderTime
        );
        return rows > 0;
    }

    public void markSendSuccess(long userId, LocalDate reminderDate, String reminderTime, long messageId) {
        jdbcTemplate.update("""
                        update learning_reminder_send_log
                        set status = 1,
                            message_id = ?,
                            error_msg = null,
                            updated_at = current_timestamp
                        where user_id = ?
                          and reminder_date = ?
                          and reminder_time = ?
                        """,
                messageId,
                userId,
                reminderDate,
                reminderTime
        );
    }

    public void markSendFailure(long userId, LocalDate reminderDate, String reminderTime, String errorMsg) {
        jdbcTemplate.update("""
                        update learning_reminder_send_log
                        set status = 2,
                            error_msg = ?,
                            updated_at = current_timestamp
                        where user_id = ?
                          and reminder_date = ?
                          and reminder_time = ?
                        """,
                errorMsg,
                userId,
                reminderDate,
                reminderTime
        );
    }
}
