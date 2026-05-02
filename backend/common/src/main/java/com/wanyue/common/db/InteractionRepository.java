package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class InteractionRepository {
    private final JdbcTemplate jdbcTemplate;

    public InteractionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isFavoriteActive(long userId, long courseId) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from course_favorite
                        where user_id = ? and course_id = ? and deleted = 0
                        """,
                Integer.class,
                userId,
                courseId
        );
        return count != null && count > 0;
    }

    public void activateFavorite(long userId, long courseId) {
        jdbcTemplate.update("""
                        insert into course_favorite(user_id, course_id, created_at, updated_at, deleted, deleted_at)
                        values (?, ?, current_timestamp, current_timestamp, 0, null)
                        on duplicate key update
                            deleted = 0,
                            deleted_at = null,
                            updated_at = current_timestamp
                        """,
                userId,
                courseId
        );
    }

    public void deactivateFavorite(long userId, long courseId) {
        jdbcTemplate.update("""
                        update course_favorite
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where user_id = ? and course_id = ? and deleted = 0
                        """,
                userId,
                courseId
        );
    }

    public List<FavoriteRow> findFavorites(long userId, int offset, int limit) {
        return jdbcTemplate.query("""
                        select f.id,
                               f.course_id,
                               c.title,
                               c.cover_url,
                               c.teacher_id,
                               u.nickname as teacher_name,
                               c.price_cent,
                               f.created_at
                        from course_favorite f
                        join course c on c.id = f.course_id and c.status = 2 and c.deleted = 0
                        join users u on u.id = c.teacher_id and u.deleted = 0
                        where f.user_id = ? and f.deleted = 0
                        order by f.updated_at desc, f.id desc
                        limit ? offset ?
                        """,
                this::mapFavoriteRow,
                userId,
                limit,
                offset
        );
    }

    public long countFavorites(long userId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from course_favorite f
                        join course c on c.id = f.course_id and c.status = 2 and c.deleted = 0
                        where f.user_id = ? and f.deleted = 0
                        """,
                Long.class,
                userId
        );
        return total == null ? 0L : total;
    }

    public boolean isFollowActive(long userId, long targetUserId) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_follow
                        where user_id = ? and target_user_id = ? and deleted = 0
                        """,
                Integer.class,
                userId,
                targetUserId
        );
        return count != null && count > 0;
    }

    public void activateFollow(long userId, long targetUserId) {
        jdbcTemplate.update("""
                        insert into user_follow(user_id, target_user_id, created_at, updated_at, deleted, deleted_at)
                        values (?, ?, current_timestamp, current_timestamp, 0, null)
                        on duplicate key update
                            deleted = 0,
                            deleted_at = null,
                            updated_at = current_timestamp
                        """,
                userId,
                targetUserId
        );
    }

    public void deactivateFollow(long userId, long targetUserId) {
        jdbcTemplate.update("""
                        update user_follow
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where user_id = ? and target_user_id = ? and deleted = 0
                        """,
                userId,
                targetUserId
        );
    }

    public long countFollowers(long targetUserId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_follow
                        where target_user_id = ?
                          and deleted = 0
                        """,
                Long.class,
                targetUserId
        );
        return total == null ? 0L : total;
    }

    public List<Long> findFollowedTeacherIds(long userId, int limit) {
        return jdbcTemplate.query("""
                        select target_user_id
                        from user_follow
                        where user_id = ?
                          and deleted = 0
                        order by updated_at desc, id desc
                        limit ?
                        """,
                (rs, rowNum) -> rs.getLong("target_user_id"),
                userId,
                limit
        );
    }

    public long createMessage(long userId, String bizType, Long bizId, String title, String content) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into user_message(user_id, biz_type, biz_id, title, content, is_read, created_at, updated_at)
                            values (?, ?, ?, ?, ?, 0, current_timestamp, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, userId);
            statement.setString(2, bizType);
            if (bizId == null) {
                statement.setObject(3, null);
            } else {
                statement.setLong(3, bizId);
            }
            statement.setString(4, title);
            statement.setString(5, content);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create message");
        }
        return key.longValue();
    }

    public List<MessageRow> findMessages(long userId, int offset, int limit) {
        return jdbcTemplate.query("""
                        select id, biz_type, biz_id, title, content, is_read, created_at
                        from user_message
                        where user_id = ? and deleted = 0
                        order by created_at desc, id desc
                        limit ? offset ?
                        """,
                this::mapMessageRow,
                userId,
                limit,
                offset
        );
    }

    public long countMessages(long userId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_message
                        where user_id = ? and deleted = 0
                        """,
                Long.class,
                userId
        );
        return total == null ? 0L : total;
    }

    public long countUnreadMessages(long userId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_message
                        where user_id = ? and is_read = 0 and deleted = 0
                        """,
                Long.class,
                userId
        );
        return total == null ? 0L : total;
    }

    public int markAllMessagesRead(long userId) {
        return jdbcTemplate.update("""
                        update user_message
                        set is_read = 1,
                            updated_at = current_timestamp
                        where user_id = ? and is_read = 0 and deleted = 0
                        """,
                userId
        );
    }

    public int markMessagesRead(long userId, List<Long> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) {
            return 0;
        }
        List<Long> safeIds = messageIds.stream().filter(id -> id != null && id > 0).distinct().toList();
        if (safeIds.isEmpty()) {
            return 0;
        }
        List<Object> args = new ArrayList<>();
        args.add(userId);
        args.addAll(safeIds);
        return jdbcTemplate.update("""
                        update user_message
                        set is_read = 1,
                            updated_at = current_timestamp
                        where user_id = ? and deleted = 0 and id in (%s)
                        """.formatted(placeholders(safeIds.size())),
                args.toArray()
        );
    }

    public List<NewsRow> findPublishedNews(String keyword, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                        select id, title, summary, cover_url, content_html, status, publish_at, created_at, updated_at
                        from news_article
                        where status = 1 and deleted = 0
                        """);
        appendNewsKeyword(sql, args, keyword);
        sql.append(" order by publish_at desc, id desc limit ? offset ? ");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapNewsRow, args.toArray());
    }

    public long countPublishedNews(String keyword) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                        select count(1)
                        from news_article
                        where status = 1 and deleted = 0
                        """);
        appendNewsKeyword(sql, args, keyword);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public Optional<NewsRow> findPublishedNewsById(long id) {
        List<NewsRow> rows = jdbcTemplate.query("""
                        select id, title, summary, cover_url, content_html, status, publish_at, created_at, updated_at
                        from news_article
                        where id = ? and status = 1 and deleted = 0
                        limit 1
                        """,
                this::mapNewsRow,
                id
        );
        return rows.stream().findFirst();
    }

    public List<NewsRow> findAdminNews(int offset, int limit) {
        return jdbcTemplate.query("""
                        select id, title, summary, cover_url, content_html, status, publish_at, created_at, updated_at
                        from news_article
                        where deleted = 0
                        order by updated_at desc, id desc
                        limit ? offset ?
                        """,
                this::mapNewsRow,
                limit,
                offset
        );
    }

    public long countAdminNews() {
        Long total = jdbcTemplate.queryForObject("select count(1) from news_article where deleted = 0", Long.class);
        return total == null ? 0L : total;
    }

    public long createNews(String title, String summary, String coverUrl, String contentHtml, int status, LocalDateTime publishAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into news_article(title, summary, cover_url, content_html, status, publish_at, created_at, updated_at)
                            values (?, ?, ?, ?, ?, ?, current_timestamp, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setString(1, title);
            statement.setString(2, summary);
            statement.setString(3, coverUrl);
            statement.setString(4, contentHtml);
            statement.setInt(5, status);
            statement.setTimestamp(6, publishAt == null ? null : Timestamp.valueOf(publishAt));
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create news");
        }
        return key.longValue();
    }

    public void updateNews(long id, String title, String summary, String coverUrl, String contentHtml, int status, LocalDateTime publishAt) {
        jdbcTemplate.update("""
                        update news_article
                        set title = ?,
                            summary = ?,
                            cover_url = ?,
                            content_html = ?,
                            status = ?,
                            publish_at = ?,
                            updated_at = current_timestamp
                        where id = ? and deleted = 0
                        """,
                title,
                summary,
                coverUrl,
                contentHtml,
                status,
                publishAt == null ? null : Timestamp.valueOf(publishAt),
                id
        );
    }

    public Optional<NewsRow> findNewsById(long id) {
        List<NewsRow> rows = jdbcTemplate.query("""
                        select id, title, summary, cover_url, content_html, status, publish_at, created_at, updated_at
                        from news_article
                        where id = ? and deleted = 0
                        limit 1
                        """,
                this::mapNewsRow,
                id
        );
        return rows.stream().findFirst();
    }

    public long createFeedback(long userId, String content, String imageUrls) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into user_feedback(user_id, content, image_urls, status, created_at, updated_at)
                            values (?, ?, ?, 0, current_timestamp, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, userId);
            statement.setString(2, content);
            statement.setString(3, imageUrls);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create feedback");
        }
        return key.longValue();
    }

    public Optional<FeedbackRow> findFeedbackById(long id) {
        List<FeedbackRow> rows = jdbcTemplate.query("""
                        select id, user_id, content, image_urls, status, created_at
                        from user_feedback
                        where id = ? and deleted = 0
                        limit 1
                        """,
                this::mapFeedbackRow,
                id
        );
        return rows.stream().findFirst();
    }

    public long createReport(
            long reporterUserId,
            String reportType,
            long targetTeacherId,
            Long targetCourseId,
            String reasonCode,
            String reasonText,
            String content,
            String evidenceUrls,
            String targetTeacherNameSnapshot,
            String targetCourseTitleSnapshot,
            String reporterNicknameSnapshot
    ) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into user_report(
                                reporter_user_id,
                                report_type,
                                target_teacher_id,
                                target_course_id,
                                reason_code,
                                reason_text,
                                content,
                                evidence_urls,
                                status,
                                admin_remark,
                                handled_by,
                                handled_at,
                                target_teacher_name_snapshot,
                                target_course_title_snapshot,
                                reporter_nickname_snapshot,
                                created_at,
                                updated_at,
                                deleted,
                                deleted_at
                            )
                            values (?, ?, ?, ?, ?, ?, ?, ?, 0, null, null, null, ?, ?, ?, current_timestamp, current_timestamp, 0, null)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, reporterUserId);
            statement.setString(2, reportType);
            statement.setLong(3, targetTeacherId);
            if (targetCourseId == null || targetCourseId <= 0) {
                statement.setObject(4, null);
            } else {
                statement.setLong(4, targetCourseId);
            }
            statement.setString(5, reasonCode);
            statement.setString(6, reasonText);
            statement.setString(7, content);
            statement.setString(8, evidenceUrls);
            statement.setString(9, targetTeacherNameSnapshot);
            statement.setString(10, targetCourseTitleSnapshot);
            statement.setString(11, reporterNicknameSnapshot);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create report");
        }
        return key.longValue();
    }

    public Optional<ReportRow> findReportById(long id) {
        List<ReportRow> rows = jdbcTemplate.query(reportSelect() + """
                        where r.id = ? and r.deleted = 0
                        limit 1
                        """,
                this::mapReportRow,
                id
        );
        return rows.stream().findFirst();
    }

    public List<ReportRow> findReportsByReporter(long reporterUserId, int offset, int limit) {
        return jdbcTemplate.query(reportSelect() + """
                        where r.reporter_user_id = ?
                          and r.deleted = 0
                        order by r.created_at desc, r.id desc
                        limit ? offset ?
                        """,
                this::mapReportRow,
                reporterUserId,
                limit,
                offset
        );
    }

    public long countReportsByReporter(long reporterUserId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_report
                        where reporter_user_id = ? and deleted = 0
                        """,
                Long.class,
                reporterUserId
        );
        return total == null ? 0L : total;
    }

    public List<ReportRow> findTeacherReports(long teacherId, String scope, int offset, int limit) {
        String sql = reportSelect() + """
                        where r.deleted = 0
                          and (
                            (? = 'SELF' and r.target_teacher_id = ? and r.report_type = 'TEACHER')
                            or
                            (? = 'COURSE' and r.target_teacher_id = ? and r.report_type = 'COURSE')
                          )
                        order by r.created_at desc, r.id desc
                        limit ? offset ?
                        """;
        return jdbcTemplate.query(sql, this::mapReportRow, scope, teacherId, scope, teacherId, limit, offset);
    }

    public long countTeacherReports(long teacherId, String scope) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_report r
                        where r.deleted = 0
                          and (
                            (? = 'SELF' and r.target_teacher_id = ? and r.report_type = 'TEACHER')
                            or
                            (? = 'COURSE' and r.target_teacher_id = ? and r.report_type = 'COURSE')
                          )
                        """,
                Long.class,
                scope,
                teacherId,
                scope,
                teacherId
        );
        return total == null ? 0L : total;
    }

    public List<ReportRow> findAdminReports(String reportType, Integer status, String keyword, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(reportSelect()).append("""
                        where r.deleted = 0
                        """);
        if (reportType != null && !reportType.isBlank()) {
            sql.append(" and r.report_type = ? ");
            args.add(reportType.trim());
        }
        if (status != null && status >= 0) {
            sql.append(" and r.status = ? ");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and (r.target_teacher_name_snapshot like ? or r.target_course_title_snapshot like ? or r.reporter_nickname_snapshot like ?) ");
            String value = "%" + keyword.trim() + "%";
            args.add(value);
            args.add(value);
            args.add(value);
        }
        sql.append(" order by r.created_at desc, r.id desc limit ? offset ? ");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapReportRow, args.toArray());
    }

    public long countAdminReports(String reportType, Integer status, String keyword) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                        select count(1)
                        from user_report r
                        where r.deleted = 0
                        """);
        if (reportType != null && !reportType.isBlank()) {
            sql.append(" and r.report_type = ? ");
            args.add(reportType.trim());
        }
        if (status != null && status >= 0) {
            sql.append(" and r.status = ? ");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and (r.target_teacher_name_snapshot like ? or r.target_course_title_snapshot like ? or r.reporter_nickname_snapshot like ?) ");
            String value = "%" + keyword.trim() + "%";
            args.add(value);
            args.add(value);
            args.add(value);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public int processReport(long id, int status, String adminRemark, long handledBy) {
        return jdbcTemplate.update("""
                        update user_report
                        set status = ?,
                            admin_remark = ?,
                            handled_by = ?,
                            handled_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ?
                          and deleted = 0
                          and status not in (2, 3)
                        """,
                status,
                adminRemark,
                handledBy,
                id
        );
    }

    public int submitReportAppeal(long id, String appealContent, String appealEvidenceUrls) {
        return jdbcTemplate.update("""
                        update user_report
                        set status = 1,
                            appeal_status = 1,
                            appeal_content = ?,
                            appeal_evidence_urls = ?,
                            appeal_submitted_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ?
                          and deleted = 0
                          and appeal_status = 0
                          and status in (2, 3)
                        """,
                appealContent,
                appealEvidenceUrls,
                id
        );
    }

    private String reportSelect() {
        return """
                select r.id,
                       r.reporter_user_id,
                       r.report_type,
                       r.target_teacher_id,
                       r.target_course_id,
                       r.reason_code,
                       r.reason_text,
                       r.content,
                       r.evidence_urls,
                       r.status,
                       r.admin_remark,
                       r.handled_by,
                       r.handled_at,
                       r.appeal_status,
                       r.appeal_content,
                       r.appeal_evidence_urls,
                       r.appeal_submitted_at,
                       r.target_teacher_name_snapshot,
                       r.target_course_title_snapshot,
                       r.reporter_nickname_snapshot,
                       r.created_at
                from user_report r
                """;
    }

    private void appendNewsKeyword(StringBuilder sql, List<Object> args, String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and (title like ? or summary like ?) ");
            String value = "%" + keyword.trim() + "%";
            args.add(value);
            args.add(value);
        }
    }

    private String placeholders(int size) {
        return String.join(", ", Collections.nCopies(size, "?"));
    }

    private FavoriteRow mapFavoriteRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new FavoriteRow(
                rs.getLong("id"),
                rs.getLong("course_id"),
                rs.getString("title"),
                rs.getString("cover_url"),
                rs.getLong("teacher_id"),
                rs.getString("teacher_name"),
                rs.getInt("price_cent"),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    private MessageRow mapMessageRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Object bizId = rs.getObject("biz_id");
        return new MessageRow(
                rs.getLong("id"),
                rs.getString("biz_type"),
                bizId == null ? null : ((Number) bizId).longValue(),
                rs.getString("title"),
                rs.getString("content"),
                rs.getBoolean("is_read"),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    private NewsRow mapNewsRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp publishAt = rs.getTimestamp("publish_at");
        return new NewsRow(
                rs.getLong("id"),
                rs.getString("title"),
                rs.getString("summary"),
                rs.getString("cover_url"),
                rs.getString("content_html"),
                rs.getInt("status"),
                publishAt == null ? null : publishAt.toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private FeedbackRow mapFeedbackRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new FeedbackRow(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("content"),
                rs.getString("image_urls"),
                rs.getInt("status"),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    private ReportRow mapReportRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Object targetCourseId = rs.getObject("target_course_id");
        Timestamp handledAt = rs.getTimestamp("handled_at");
        Timestamp appealSubmittedAt = rs.getTimestamp("appeal_submitted_at");
        return new ReportRow(
                rs.getLong("id"),
                rs.getLong("reporter_user_id"),
                rs.getString("reporter_nickname_snapshot"),
                rs.getString("report_type"),
                rs.getLong("target_teacher_id"),
                targetCourseId == null ? null : ((Number) targetCourseId).longValue(),
                rs.getString("target_teacher_name_snapshot"),
                rs.getString("target_course_title_snapshot"),
                rs.getString("reason_code"),
                rs.getString("reason_text"),
                rs.getString("content"),
                rs.getString("evidence_urls"),
                rs.getInt("status"),
                rs.getString("admin_remark"),
                rs.getObject("handled_by") == null ? null : ((Number) rs.getObject("handled_by")).longValue(),
                handledAt == null ? null : handledAt.toLocalDateTime(),
                rs.getInt("appeal_status"),
                rs.getString("appeal_content"),
                rs.getString("appeal_evidence_urls"),
                appealSubmittedAt == null ? null : appealSubmittedAt.toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    public record FavoriteRow(long id, long courseId, String title, String coverUrl, long teacherId, String teacherName, int priceCent, LocalDateTime createdAt) {
    }

    public record MessageRow(long id, String bizType, Long bizId, String title, String content, boolean read, LocalDateTime createdAt) {
    }

    public record NewsRow(long id, String title, String summary, String coverUrl, String contentHtml, int status, LocalDateTime publishAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record FeedbackRow(long id, long userId, String content, String imageUrls, int status, LocalDateTime createdAt) {
    }

    // ===== 课程评分 =====

    public record ReviewRow(long id, long userId, long courseId, long orderId, int rating,
                            String tags, String content, String nickname, String avatar,
                            LocalDateTime createdAt) {}

    public ReviewRow findReviewByUserAndCourse(long userId, long courseId) {
        List<ReviewRow> rows = jdbcTemplate.query(
                "select r.id, r.user_id, r.course_id, r.order_id, r.rating, r.tags, r.content, " +
                "u.nickname, u.avatar, r.created_at " +
                "from course_review r join users u on r.user_id = u.id " +
                "where r.user_id = ? and r.course_id = ? and r.deleted = 0",
                this::mapReviewRow, userId, courseId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insertReview(long userId, long courseId, long orderId, int rating, String tags, String content) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "insert into course_review (user_id, course_id, order_id, rating, tags, content) values (?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setLong(2, courseId);
            ps.setLong(3, orderId);
            ps.setInt(4, rating);
            ps.setString(5, tags);
            ps.setString(6, content);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) throw new IllegalStateException("Failed to create course review");
        return key.longValue();
    }

    public void updateCourseRatingSummary(long courseId, double avgRating, int reviewCount) {
        jdbcTemplate.update(
                "update course set avg_rating = ?, review_count = ? where id = ?",
                avgRating, reviewCount, courseId);
    }

    public List<ReviewRow> listReviewsByCourse(long courseId, int offset, int limit) {
        return jdbcTemplate.query(
                "select r.id, r.user_id, r.course_id, r.order_id, r.rating, r.tags, r.content, " +
                "u.nickname, u.avatar, r.created_at " +
                "from course_review r join users u on r.user_id = u.id " +
                "where r.course_id = ? and r.deleted = 0 " +
                "order by r.created_at desc limit ? offset ?",
                this::mapReviewRow, courseId, limit, offset);
    }

    public long countReviewsByCourse(long courseId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(1) from course_review where course_id = ? and deleted = 0",
                Long.class, courseId);
        return count != null ? count : 0L;
    }

    public java.util.Map<Integer, Long> ratingDistribution(long courseId) {
        List<java.util.Map<String, Object>> rows = jdbcTemplate.queryForList(
                "select rating, count(1) as cnt from course_review where course_id = ? and deleted = 0 group by rating",
                courseId);
        java.util.Map<Integer, Long> dist = new java.util.LinkedHashMap<>();
        for (int i = 5; i >= 1; i--) dist.put(i, 0L);
        for (var row : rows) {
            int rating = ((Number) row.get("rating")).intValue();
            long cnt = ((Number) row.get("cnt")).longValue();
            dist.put(rating, cnt);
        }
        return dist;
    }

    public boolean hasUserBoughtCourse(long userId, long courseId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(1) from course_access where user_id = ? and course_id = ? and deleted = 0",
                Long.class, userId, courseId);
        return count != null && count > 0;
    }

    private ReviewRow mapReviewRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new ReviewRow(
                rs.getLong("id"), rs.getLong("user_id"), rs.getLong("course_id"),
                rs.getLong("order_id"), rs.getInt("rating"),
                rs.getString("tags"), rs.getString("content"),
                rs.getString("nickname"), rs.getString("avatar"),
                rs.getTimestamp("created_at").toLocalDateTime());
    }

    public record ReportRow(
            long id,
            long reporterUserId,
            String reporterNicknameSnapshot,
            String reportType,
            long targetTeacherId,
            Long targetCourseId,
            String targetTeacherNameSnapshot,
            String targetCourseTitleSnapshot,
            String reasonCode,
            String reasonText,
            String content,
            String evidenceUrls,
            int status,
            String adminRemark,
            Long handledBy,
            LocalDateTime handledAt,
            int appealStatus,
            String appealContent,
            String appealEvidenceUrls,
            LocalDateTime appealSubmittedAt,
            LocalDateTime createdAt
    ) {
    }
}
