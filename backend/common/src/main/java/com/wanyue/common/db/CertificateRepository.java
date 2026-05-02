package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.security.SecureRandom;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Repository
public class CertificateRepository {
    private static final DateTimeFormatter CERT_DATE_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;

    public CertificateRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record CertificateViewRow(
            long id,
            long userId,
            long courseId,
            String certificateNo,
            LocalDateTime completedAt,
            LocalDateTime createdAt,
            String courseTitle,
            String courseCoverUrl,
            String userName,
            String teacherName
    ) {
    }

    public Optional<UserCertificateRecord> findByUserAndCourse(long userId, long courseId) {
        List<UserCertificateRecord> rows = jdbcTemplate.query("""
                        select id, user_id, course_id, certificate_no, completed_at, created_at
                        from user_certificate
                        where user_id = ?
                          and course_id = ?
                        limit 1
                        """,
                this::mapCertificate,
                userId,
                courseId
        );
        return rows.stream().findFirst();
    }

    public Optional<CertificateViewRow> findViewByUserAndCourse(long userId, long courseId) {
        List<CertificateViewRow> rows = jdbcTemplate.query(selectViewSql() + """
                        where uc.user_id = ?
                          and uc.course_id = ?
                        limit 1
                        """,
                this::mapViewRow,
                userId,
                courseId
        );
        return rows.stream().findFirst();
    }

    public Optional<CertificateViewRow> findViewByIdAndUser(long certificateId, long userId) {
        List<CertificateViewRow> rows = jdbcTemplate.query(selectViewSql() + """
                        where uc.id = ?
                          and uc.user_id = ?
                        limit 1
                        """,
                this::mapViewRow,
                certificateId,
                userId
        );
        return rows.stream().findFirst();
    }

    public List<CertificateViewRow> listByUser(long userId) {
        return jdbcTemplate.query(selectViewSql() + """
                        where uc.user_id = ?
                        order by uc.completed_at desc, uc.id desc
                        """,
                this::mapViewRow,
                userId
        );
    }

    public long insert(long userId, long courseId, String certificateNo, LocalDateTime completedAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into user_certificate(
                                user_id,
                                course_id,
                                certificate_no,
                                completed_at,
                                created_at
                            )
                            values (?, ?, ?, ?, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, userId);
            statement.setLong(2, courseId);
            statement.setString(3, certificateNo);
            statement.setTimestamp(4, Timestamp.valueOf(completedAt));
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create certificate");
        }
        return key.longValue();
    }

    public String generateUniqueCertificateNo() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = "CTF-" + LocalDate.now().format(CERT_DATE_FORMATTER) + "-" + randomHex();
            if (!existsByCertificateNo(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Failed to generate unique certificate number");
    }

    private boolean existsByCertificateNo(String certificateNo) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_certificate
                        where certificate_no = ?
                        """,
                Integer.class,
                certificateNo
        );
        return count != null && count > 0;
    }

    private String randomHex() {
        int value = RANDOM.nextInt(0x1000000);
        return String.format("%06X", value);
    }

    private String selectViewSql() {
        return """
                select uc.id,
                       uc.user_id,
                       uc.course_id,
                       uc.certificate_no,
                       uc.completed_at,
                       uc.created_at,
                       c.title as course_title,
                       c.cover_url as course_cover_url,
                       u.nickname as user_name,
                       t.nickname as teacher_name
                from user_certificate uc
                join course c on c.id = uc.course_id and c.deleted = 0
                join users u on u.id = uc.user_id and u.deleted = 0
                left join users t on t.id = c.teacher_id and t.deleted = 0
                """;
    }

    private UserCertificateRecord mapCertificate(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new UserCertificateRecord(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getLong("course_id"),
                rs.getString("certificate_no"),
                rs.getTimestamp("completed_at").toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    private CertificateViewRow mapViewRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new CertificateViewRow(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getLong("course_id"),
                rs.getString("certificate_no"),
                rs.getTimestamp("completed_at").toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getString("course_title"),
                rs.getString("course_cover_url"),
                rs.getString("user_name"),
                rs.getString("teacher_name")
        );
    }
}
