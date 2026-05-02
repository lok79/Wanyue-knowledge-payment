package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class TeacherAuthRepository {
    private final JdbcTemplate jdbcTemplate;

    public TeacherAuthRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<TeacherAuthApplyRecord> findLatestByUserId(long userId) {
        List<TeacherAuthApplyRecord> rows = jdbcTemplate.query("""
                        select id, user_id, real_name, intro, cert_files, status, audit_remark, audited_by, audited_at, created_at, updated_at
                        from teacher_auth_apply
                        where user_id = ? and deleted = 0
                        order by id desc
                        limit 1
                        """,
                (rs, rowNum) -> new TeacherAuthApplyRecord(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getString("real_name"),
                        rs.getString("intro"),
                        rs.getString("cert_files"),
                        rs.getInt("status"),
                        rs.getString("audit_remark"),
                        getNullableLong(rs, "audited_by"),
                        rs.getTimestamp("audited_at") == null ? null : rs.getTimestamp("audited_at").toLocalDateTime(),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getTimestamp("updated_at").toLocalDateTime()
                ),
                userId);
        return rows.stream().findFirst();
    }

    public Optional<TeacherAuthApplyRecord> findPendingByUserId(long userId) {
        List<TeacherAuthApplyRecord> rows = jdbcTemplate.query("""
                        select id, user_id, real_name, intro, cert_files, status, audit_remark, audited_by, audited_at, created_at, updated_at
                        from teacher_auth_apply
                        where user_id = ? and status = 1 and deleted = 0
                        order by id desc
                        limit 1
                        """,
                (rs, rowNum) -> new TeacherAuthApplyRecord(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getString("real_name"),
                        rs.getString("intro"),
                        rs.getString("cert_files"),
                        rs.getInt("status"),
                        rs.getString("audit_remark"),
                        getNullableLong(rs, "audited_by"),
                        rs.getTimestamp("audited_at") == null ? null : rs.getTimestamp("audited_at").toLocalDateTime(),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getTimestamp("updated_at").toLocalDateTime()
                ),
                userId);
        return rows.stream().findFirst();
    }

    public Optional<TeacherAuthApplyRecord> findById(long id) {
        List<TeacherAuthApplyRecord> rows = jdbcTemplate.query("""
                        select id, user_id, real_name, intro, cert_files, status, audit_remark, audited_by, audited_at, created_at, updated_at
                        from teacher_auth_apply
                        where id = ? and deleted = 0
                        limit 1
                        """,
                (rs, rowNum) -> new TeacherAuthApplyRecord(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getString("real_name"),
                        rs.getString("intro"),
                        rs.getString("cert_files"),
                        rs.getInt("status"),
                        rs.getString("audit_remark"),
                        getNullableLong(rs, "audited_by"),
                        rs.getTimestamp("audited_at") == null ? null : rs.getTimestamp("audited_at").toLocalDateTime(),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getTimestamp("updated_at").toLocalDateTime()
                ),
                id);
        return rows.stream().findFirst();
    }

    public long create(long userId, String realName, String intro, String certFiles) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into teacher_auth_apply(user_id, real_name, intro, cert_files, status, created_at, updated_at)
                            values (?, ?, ?, ?, 1, current_timestamp, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, userId);
            statement.setString(2, realName);
            statement.setString(3, intro);
            statement.setString(4, certFiles);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create teacher auth apply");
        }
        return key.longValue();
    }

    public List<TeacherAuthPendingRecord> findPendingPage(int offset, int limit) {
        return jdbcTemplate.query("""
                        select a.id, a.user_id, u.mobile, u.nickname, a.real_name, a.intro, a.cert_files, a.created_at
                        from teacher_auth_apply a
                        join users u on u.id = a.user_id
                        where a.status = 1 and a.deleted = 0 and u.deleted = 0
                        order by a.created_at asc, a.id asc
                        limit ? offset ?
                        """,
                (rs, rowNum) -> new TeacherAuthPendingRecord(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getString("mobile"),
                        rs.getString("nickname"),
                        rs.getString("real_name"),
                        rs.getString("intro"),
                        rs.getString("cert_files"),
                        rs.getTimestamp("created_at").toLocalDateTime()
                ),
                limit, offset);
    }

    public long countPending() {
        Long total = jdbcTemplate.queryForObject("select count(1) from teacher_auth_apply where status = 1 and deleted = 0", Long.class);
        return total == null ? 0L : total;
    }

    public void audit(long id, int status, String remark, long auditedBy, LocalDateTime auditedAt) {
        jdbcTemplate.update("""
                        update teacher_auth_apply
                        set status = ?, audit_remark = ?, audited_by = ?, audited_at = ?, updated_at = current_timestamp
                        where id = ?
                        """,
                status, remark, auditedBy, auditedAt, id);
    }

    private Long getNullableLong(java.sql.ResultSet resultSet, String column) throws java.sql.SQLException {
        long value = resultSet.getLong(column);
        return resultSet.wasNull() ? null : value;
    }
}
