package com.wanyue.common.db;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public class AuditRepository {
    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<AuditLogRow> AUDIT_LOG_ROW_MAPPER = (rs, rowNum) -> new AuditLogRow(
            rs.getLong("id"),
            rs.getLong("operator_id"),
            rs.getString("action"),
            rs.getString("target_type"),
            rs.getString("target_id"),
            rs.getString("before_json"),
            rs.getString("after_json"),
            rs.getString("request_id"),
            rs.getTimestamp("created_at").toLocalDateTime()
    );

    public AuditRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void record(Long operatorId, String action, String targetType, String targetId, String beforeJson, String afterJson, String requestId) {
        jdbcTemplate.update("""
                        insert into audit_log(operator_id, action, target_type, target_id, before_json, after_json, request_id, created_at)
                        values (?, ?, ?, ?, ?, ?, ?, current_timestamp)
                """,
                operatorId, action, targetType, targetId, beforeJson, afterJson, requestId);
    }

    public List<AuditLogRow> findCourseLessonDeleteLogs(long courseId) {
        return jdbcTemplate.query("""
                        select id,
                               operator_id,
                               action,
                               target_type,
                               target_id,
                               before_json,
                               after_json,
                               request_id,
                               created_at
                        from audit_log
                        where action = 'COURSE_LESSON_DELETE'
                          and target_type = 'COURSE_LESSON'
                          and (after_json like ? or after_json like ?)
                        order by id desc
                        """,
                AUDIT_LOG_ROW_MAPPER,
                "%\"courseId\":" + courseId + ",%",
                "%\"courseId\":" + courseId + "}%"
        );
    }

    public record AuditLogRow(
            long id,
            long operatorId,
            String action,
            String targetType,
            String targetId,
            String beforeJson,
            String afterJson,
            String requestId,
            LocalDateTime createdAt
    ) {
    }
}
