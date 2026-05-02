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
public class CourseRepository {
    private static final String COURSE_OVERVIEW_SELECT = """
            select c.id,
                   c.teacher_id,
                   c.category_id,
                   c.title,
                   c.cover_url,
                   c.course_type,
                   c.content_form,
                   c.price_cent,
                   c.pay_type,
                   c.trial_enabled,
                   c.status,
                   c.sale_status,
                   c.current_version_no,
                   c.publish_at,
                   c.audit_remark,
                   c.off_shelf_status,
                   c.off_shelf_reason,
                   c.off_shelf_audit_remark,
                   c.off_shelf_apply_at,
                   c.is_hot,
                   c.buy_count,
                   c.avg_rating,
                   c.review_count,
                   c.created_at,
                   c.updated_at,
                   u.nickname as teacher_name,
                   cc.name as category_name,
                   coalesce(ls.lesson_count, 0) as lesson_count
            from course c
            join users u on u.id = c.teacher_id and u.deleted = 0
            left join course_category cc on cc.id = c.category_id and cc.deleted = 0
            left join (
                select course_id, count(1) as lesson_count
                from course_lesson
                where status = 1 and deleted = 0
                group by course_id
            ) ls on ls.course_id = c.id
            """;
    private static final String COURSE_DRAFT_SELECT = """
            select id,
                   course_id,
                   teacher_id,
                   category_id,
                   title,
                   cover_url,
                   course_type,
                   content_form,
                   price_cent,
                   pay_type,
                   trial_enabled,
                   status,
                   audit_remark,
                   source_version_no,
                   target_version_no,
                   is_hot,
                   created_at,
                   updated_at
            from course_draft
            """;
    private static final String COURSE_DRAFT_LESSON_SELECT = """
            select id,
                   draft_id,
                   lesson_type,
                   title,
                   media_url,
                   vod_video_id,
                   content_html,
                   external_platform,
                   external_ref,
                   external_url,
                   duration_sec,
                   sort,
                   status,
                   is_trial,
                   created_at,
                   updated_at
            from course_draft_lesson
            """;
    private static final String COURSE_LESSON_SELECT = """
            select id,
                   course_id,
                   lesson_type,
                   title,
                   media_url,
                   vod_video_id,
                   content_html,
                   external_platform,
                   external_ref,
                   external_url,
                   duration_sec,
                   sort,
                   status,
                   is_trial,
                   created_at,
                   updated_at
            from course_lesson
            """;

    private final JdbcTemplate jdbcTemplate;

    public CourseRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<CourseCategoryRecord> findActiveCategories() {
        return jdbcTemplate.query("""
                        select id, parent_id, name, sort, status, created_at, updated_at
                        from course_category
                        where status = 1 and deleted = 0
                        order by sort asc, id asc
                        """,
                (rs, rowNum) -> new CourseCategoryRecord(
                        rs.getLong("id"),
                        rs.getLong("parent_id"),
                        rs.getString("name"),
                        rs.getInt("sort"),
                        rs.getInt("status"),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getTimestamp("updated_at").toLocalDateTime()
                ));
    }

    public Optional<CourseCategoryRecord> findActiveCategoryById(long id) {
        List<CourseCategoryRecord> rows = jdbcTemplate.query("""
                        select id, parent_id, name, sort, status, created_at, updated_at
                        from course_category
                        where id = ? and status = 1 and deleted = 0
                        limit 1
                        """,
                (rs, rowNum) -> new CourseCategoryRecord(
                        rs.getLong("id"),
                        rs.getLong("parent_id"),
                        rs.getString("name"),
                        rs.getInt("sort"),
                        rs.getInt("status"),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getTimestamp("updated_at").toLocalDateTime()
                ),
                id
        );
        return rows.stream().findFirst();
    }

    public List<CourseOverviewRecord> findHomeHotCourses(int limit) {
        return jdbcTemplate.query(COURSE_OVERVIEW_SELECT + """
                        where c.status = 2 and c.sale_status = 1 and c.deleted = 0
                          and upper(c.course_type) not like '%LIVE%'
                        order by c.is_hot desc, c.buy_count desc, c.publish_at desc, c.id desc
                        limit ?
                        """,
                this::mapCourseOverview,
                limit
        );
    }

    public List<CourseOverviewRecord> findHomeNewestCourses(int limit) {
        return jdbcTemplate.query(COURSE_OVERVIEW_SELECT + """
                        where c.status = 2 and c.sale_status = 1 and c.deleted = 0
                          and upper(c.course_type) not like '%LIVE%'
                        order by c.publish_at desc, c.id desc
                        limit ?
                        """,
                this::mapCourseOverview,
                limit
        );
    }

    public List<CourseOverviewRecord> findPublishedCourses(Long categoryId, String contentType, String keyword, String sort, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(COURSE_OVERVIEW_SELECT)
                .append(" where c.status = 2 and c.sale_status = 1 and c.deleted = 0 and upper(c.course_type) not like '%LIVE%' ");
        appendCourseFilter(sql, args, categoryId, contentType, keyword);
        appendFreeOnlyFilter(sql, sort);
        sql.append(switch (sort) {
            case "hot" -> " order by c.is_hot desc, c.buy_count desc, c.publish_at desc, c.id desc ";
            case "priceAsc" -> " order by case when c.price_cent <= 0 or upper(c.pay_type) = 'FREE' then 0 else 1 end asc, c.price_cent asc, c.publish_at desc, c.id desc ";
            case "priceDesc" -> " order by c.price_cent desc, c.publish_at desc, c.id desc ";
            case "free" -> " order by c.publish_at desc, c.id desc ";
            default -> " order by c.publish_at desc, c.id desc ";
        });
        sql.append(" limit ? offset ? ");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapCourseOverview, args.toArray());
    }

    public List<CourseOverviewRecord> findPublishedCoursesByTeacher(long teacherId, Long excludeCourseId, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(COURSE_OVERVIEW_SELECT)
                .append("""
                        where c.status = 2
                          and c.sale_status = 1
                          and c.deleted = 0
                          and c.teacher_id = ?
                          and upper(c.course_type) not like '%LIVE%'
                        """);
        args.add(teacherId);
        if (excludeCourseId != null && excludeCourseId > 0) {
            sql.append(" and c.id <> ? ");
            args.add(excludeCourseId);
        }
        sql.append(" order by c.is_hot desc, c.buy_count desc, c.publish_at desc, c.id desc limit ? offset ? ");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapCourseOverview, args.toArray());
    }

    public long countPublishedCourses(Long categoryId, String contentType, String keyword, String sort) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                select count(1)
                from course c
                join users u on u.id = c.teacher_id
                where c.status = 2 and c.sale_status = 1 and c.deleted = 0 and u.deleted = 0
                  and upper(c.course_type) not like '%LIVE%'
                """);
        appendCourseFilter(sql, args, categoryId, contentType, keyword);
        appendFreeOnlyFilter(sql, sort);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public long countPublishedCoursesByTeacher(long teacherId, Long excludeCourseId) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                select count(1)
                from course c
                join users u on u.id = c.teacher_id
                where c.status = 2
                  and c.sale_status = 1
                  and c.deleted = 0
                  and u.deleted = 0
                  and c.teacher_id = ?
                  and upper(c.course_type) not like '%LIVE%'
                """);
        args.add(teacherId);
        if (excludeCourseId != null && excludeCourseId > 0) {
            sql.append(" and c.id <> ? ");
            args.add(excludeCourseId);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public Optional<CourseOverviewRecord> findPublishedById(long courseId) {
        List<CourseOverviewRecord> rows = jdbcTemplate.query(COURSE_OVERVIEW_SELECT + """
                        where c.id = ? and c.status = 2 and c.sale_status = 1 and c.deleted = 0
                        limit 1
                        """,
                this::mapCourseOverview,
                courseId
        );
        return rows.stream().findFirst();
    }

    public Optional<CourseOverviewRecord> findCourseById(long courseId) {
        List<CourseOverviewRecord> rows = jdbcTemplate.query(COURSE_OVERVIEW_SELECT + """
                        where c.id = ? and c.deleted = 0
                        limit 1
                        """,
                this::mapCourseOverview,
                courseId
        );
        return rows.stream().findFirst();
    }

    public List<CourseOverviewRecord> findPublishedByIds(List<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return Collections.emptyList();
        }
        String placeholders = String.join(", ", Collections.nCopies(courseIds.size(), "?"));
        return jdbcTemplate.query((COURSE_OVERVIEW_SELECT + """
                        where c.status = 2
                          and c.sale_status = 1
                          and c.deleted = 0
                          and c.id in (%s)
                        """).formatted(placeholders),
                this::mapCourseOverview,
                courseIds.toArray()
        );
    }

    public List<CourseOverviewRecord> findTeacherCourses(long teacherId, String keyword, Integer status, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(COURSE_OVERVIEW_SELECT)
                .append(" where c.teacher_id = ? and c.deleted = 0 ");
        args.add(teacherId);
        if (status != null) {
            sql.append(" and c.status = ? ");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and c.title like ? ");
            args.add("%" + keyword.trim() + "%");
        }
        sql.append(" order by c.updated_at desc, c.id desc limit ? offset ? ");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapCourseOverview, args.toArray());
    }

    public long countTeacherCourses(long teacherId, String keyword, Integer status) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                select count(1)
                from course c
                where c.teacher_id = ? and c.deleted = 0
                """);
        args.add(teacherId);
        if (status != null) {
            sql.append(" and c.status = ? ");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and c.title like ? ");
            args.add("%" + keyword.trim() + "%");
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<CourseOverviewRecord> findPendingCourses(int offset, int limit) {
        return jdbcTemplate.query(COURSE_OVERVIEW_SELECT + """
                        where c.deleted = 0
                          and (
                            c.status = 0
                            or (c.status = 2 and c.off_shelf_status = 1)
                            or exists (
                                select 1
                                from course_draft cd
                                where cd.course_id = c.id
                                  and cd.status = 0
                                  and cd.deleted = 0
                            )
                          )
                        order by case when c.status = 0 then 0 else 1 end asc,
                                 coalesce(c.off_shelf_apply_at, c.updated_at) asc,
                                 c.id asc
                        limit ? offset ?
                        """,
                this::mapCourseOverview,
                limit,
                offset
        );
    }

    public long countPendingCourses() {
        Long total = jdbcTemplate.queryForObject("""
                select count(1)
                from course
                where deleted = 0
                  and (
                    status = 0
                    or (status = 2 and off_shelf_status = 1)
                    or exists (
                        select 1
                        from course_draft cd
                        where cd.course_id = course.id
                          and cd.status = 0
                          and cd.deleted = 0
                    )
                  )
                """,
                Long.class
        );
        return total == null ? 0L : total;
    }

    public List<AdminCourseReviewRecord> findAdminCourseReviews(int offset, int limit) {
        return jdbcTemplate.query("""
                        select c.id,
                               c.teacher_id,
                               c.category_id,
                               c.title,
                               c.cover_url,
                               c.course_type,
                               c.content_form,
                               c.price_cent,
                               c.pay_type,
                               c.trial_enabled,
                               c.status,
                               c.sale_status,
                               c.current_version_no,
                               c.audit_remark,
                               c.off_shelf_status,
                               c.off_shelf_reason,
                               c.off_shelf_audit_remark,
                               c.off_shelf_apply_at,
                               c.is_hot,
                               c.updated_at,
                               u.nickname as teacher_name,
                               cc.name as category_name,
                               coalesce(ls.lesson_count, 0) as lesson_count,
                               la.audit_action,
                               la.audited_at
                        from course c
                        join users u on u.id = c.teacher_id and u.deleted = 0
                        left join course_category cc on cc.id = c.category_id and cc.deleted = 0
                        left join (
                            select course_id, count(1) as lesson_count
                            from course_lesson
                            where status = 1 and deleted = 0
                            group by course_id
                        ) ls on ls.course_id = c.id
                        left join (
                            select cast(al.target_id as unsigned) as course_id,
                                   al.action as audit_action,
                                   al.created_at as audited_at
                            from audit_log al
                            join (
                                select target_id, max(id) as max_id
                                from audit_log
                                where target_type = 'COURSE'
                                  and action in ('COURSE_AUDIT_PASS', 'COURSE_AUDIT_REJECT')
                                group by target_id
                            ) latest on latest.max_id = al.id
                        ) la on la.course_id = c.id
                        where c.deleted = 0
                          and (
                            c.status = 0
                            or (c.status = 2 and c.off_shelf_status = 1)
                            or la.course_id is not null
                          )
                        order by case
                                     when c.status = 0 then 0
                                     when c.status = 2 and c.off_shelf_status = 1 then 1
                                     else 2
                                 end asc,
                                 coalesce(
                                     case
                                         when c.status = 0 then c.updated_at
                                         when c.status = 2 and c.off_shelf_status = 1 then c.off_shelf_apply_at
                                         else la.audited_at
                                     end,
                                     c.updated_at
                                 ) desc,
                                 c.id desc
                        limit ? offset ?
                        """,
                this::mapAdminCourseReview,
                limit,
                offset
        );
    }

    public long countAdminCourseReviews() {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from course c
                        left join (
                            select cast(al.target_id as unsigned) as course_id
                            from audit_log al
                            join (
                                select target_id, max(id) as max_id
                                from audit_log
                                where target_type = 'COURSE'
                                  and action in ('COURSE_AUDIT_PASS', 'COURSE_AUDIT_REJECT')
                                group by target_id
                            ) latest on latest.max_id = al.id
                        ) la on la.course_id = c.id
                        where c.deleted = 0
                          and (
                            c.status = 0
                            or (c.status = 2 and c.off_shelf_status = 1)
                            or la.course_id is not null
                          )
                        """,
                Long.class
        );
        return total == null ? 0L : total;
    }

    public long createCourse(
            long teacherId,
            long categoryId,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            boolean hot
    ) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into course(
                                teacher_id,
                                category_id,
                                title,
                                cover_url,
                                course_type,
                                content_form,
                                price_cent,
                                pay_type,
                                trial_enabled,
                                status,
                                sale_status,
                                current_version_no,
                                publish_at,
                                audit_remark,
                                is_hot,
                                buy_count,
                                created_at,
                                updated_at
                            )
                            values (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, 1, 1, null, null, ?, 0, current_timestamp, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, teacherId);
            statement.setLong(2, categoryId);
            statement.setString(3, title);
            statement.setString(4, coverUrl);
            statement.setString(5, courseType);
            statement.setString(6, contentForm);
            statement.setInt(7, priceCent);
            statement.setString(8, payType);
            statement.setBoolean(9, trialEnabled);
            statement.setBoolean(10, hot);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create course");
        }
        return key.longValue();
    }

    public void updateCourse(
            long id,
            long categoryId,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            boolean hot
    ) {
        jdbcTemplate.update("""
                        update course
                        set category_id = ?,
                            title = ?,
                            cover_url = ?,
                            course_type = ?,
                            content_form = ?,
                            price_cent = ?,
                            pay_type = ?,
                            trial_enabled = ?,
                            is_hot = ?,
                            updated_at = current_timestamp
                        where id = ?
                        """,
                categoryId,
                title,
                coverUrl,
                courseType,
                contentForm,
                priceCent,
                payType,
                trialEnabled,
                hot,
                id
        );
    }

    public void updateCourseStatus(long id, int status, String auditRemark, LocalDateTime publishAt) {
        jdbcTemplate.update("""
                        update course
                        set status = ?,
                            audit_remark = ?,
                            publish_at = ?,
                            updated_at = current_timestamp
                        where id = ?
                        """,
                status,
                auditRemark,
                publishAt == null ? null : Timestamp.valueOf(publishAt),
                id
        );
    }

    public void updateCourseSaleStatus(long id, int saleStatus) {
        jdbcTemplate.update("""
                        update course
                        set sale_status = ?,
                            updated_at = current_timestamp
                        where id = ?
                        """,
                saleStatus,
                id
        );
    }

    public void updateCourseVersionAndSaleStatus(long id, int saleStatus, int currentVersionNo, LocalDateTime publishAt) {
        jdbcTemplate.update("""
                        update course
                        set sale_status = ?,
                            current_version_no = ?,
                            publish_at = ?,
                            updated_at = current_timestamp
                        where id = ?
                        """,
                saleStatus,
                currentVersionNo,
                publishAt == null ? null : Timestamp.valueOf(publishAt),
                id
        );
    }

    public void updateCourseOffShelf(long id, int offShelfStatus, String reason, String auditRemark, LocalDateTime applyAt) {
        jdbcTemplate.update("""
                        update course
                        set off_shelf_status = ?,
                            off_shelf_reason = ?,
                            off_shelf_audit_remark = ?,
                            off_shelf_apply_at = ?,
                            updated_at = current_timestamp
                        where id = ?
                        """,
                offShelfStatus,
                reason,
                auditRemark,
                applyAt == null ? null : Timestamp.valueOf(applyAt),
                id
        );
    }

    public List<CourseLessonRecord> findLessonsByCourseId(long courseId) {
        return jdbcTemplate.query(COURSE_LESSON_SELECT + """
                        where course_id = ? and deleted = 0
                        order by sort asc, id asc
                        """,
                this::mapCourseLesson,
                courseId
        );
    }

    public Optional<CourseLessonRecord> findLessonById(long courseId, long lessonId) {
        List<CourseLessonRecord> rows = jdbcTemplate.query(COURSE_LESSON_SELECT + """
                        where course_id = ? and id = ? and deleted = 0
                        limit 1
                        """,
                this::mapCourseLesson,
                courseId,
                lessonId
        );
        return rows.stream().findFirst();
    }

    public Optional<CourseLessonRecord> findActiveLessonById(long lessonId) {
        List<CourseLessonRecord> rows = jdbcTemplate.query(COURSE_LESSON_SELECT + """
                        where id = ? and status = 1 and deleted = 0
                        limit 1
                        """,
                this::mapCourseLesson,
                lessonId
        );
        return rows.stream().findFirst();
    }

    public List<CourseLessonRecord> findActiveLessonsByCourseIds(List<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return Collections.emptyList();
        }
        String placeholders = String.join(", ", Collections.nCopies(courseIds.size(), "?"));
        return jdbcTemplate.query((COURSE_LESSON_SELECT + """
                        where status = 1
                          and deleted = 0
                          and course_id in (%s)
                        order by course_id asc, sort asc, id asc
                        """).formatted(placeholders),
                this::mapCourseLesson,
                courseIds.toArray()
        );
    }

    public long createLesson(
            long courseId,
            String lessonType,
            String title,
            String mediaUrl,
            String vodVideoId,
            String contentHtml,
            String externalPlatform,
            String externalRef,
            String externalUrl,
            int durationSec,
            int sort,
            int status,
            boolean isTrial
    ) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into course_lesson(
                                course_id,
                                lesson_type,
                                title,
                                media_url,
                                vod_video_id,
                                content_html,
                                external_platform,
                                external_ref,
                                external_url,
                                duration_sec,
                                sort,
                                status,
                                is_trial,
                                created_at,
                                updated_at
                            )
                            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, courseId);
            statement.setString(2, lessonType);
            statement.setString(3, title);
            statement.setString(4, mediaUrl);
            statement.setString(5, vodVideoId);
            statement.setString(6, contentHtml);
            statement.setString(7, externalPlatform);
            statement.setString(8, externalRef);
            statement.setString(9, externalUrl);
            statement.setInt(10, durationSec);
            statement.setInt(11, sort);
            statement.setInt(12, status);
            statement.setBoolean(13, isTrial);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create lesson");
        }
        return key.longValue();
    }

    public void updateLesson(
            long lessonId,
            String lessonType,
            String title,
            String mediaUrl,
            String vodVideoId,
            String contentHtml,
            String externalPlatform,
            String externalRef,
            String externalUrl,
            int durationSec,
            int sort,
            int status,
            boolean isTrial
    ) {
        jdbcTemplate.update("""
                        update course_lesson
                        set lesson_type = ?,
                            title = ?,
                            media_url = ?,
                            vod_video_id = ?,
                            content_html = ?,
                            external_platform = ?,
                            external_ref = ?,
                            external_url = ?,
                            duration_sec = ?,
                            sort = ?,
                            status = ?,
                            is_trial = ?,
                            updated_at = current_timestamp
                        where id = ?
                        """,
                lessonType,
                title,
                mediaUrl,
                vodVideoId,
                contentHtml,
                externalPlatform,
                externalRef,
                externalUrl,
                durationSec,
                sort,
                status,
                isTrial,
                lessonId
        );
    }

    public void deleteLesson(long lessonId) {
        jdbcTemplate.update("""
                        update course_lesson
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ? and deleted = 0
                        """,
                lessonId
        );
    }

    public void updateLessonDurationIfGreater(long lessonId, int durationSec) {
        if (durationSec <= 0) {
            return;
        }
        jdbcTemplate.update("""
                        update course_lesson
                        set duration_sec = ?,
                            updated_at = current_timestamp
                        where id = ?
                          and duration_sec < ?
                        """,
                durationSec,
                lessonId,
                durationSec
        );
    }

    public long countActiveLessons(long courseId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from course_lesson
                        where course_id = ? and status = 1 and deleted = 0
                        """,
                Long.class,
                courseId
        );
        return total == null ? 0L : total;
    }

    public boolean hasCourseAccess(long userId, long courseId) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from course_access
                        where user_id = ?
                          and course_id = ?
                          and access_status = 1
                          and deleted = 0
                        """,
                Integer.class,
                userId,
                courseId
        );
        return count != null && count > 0;
    }

    public List<CourseDraftRecord> findTeacherDrafts(long teacherId) {
        return jdbcTemplate.query(COURSE_DRAFT_SELECT + """
                        where teacher_id = ?
                          and deleted = 0
                        order by updated_at desc, id desc
                        """,
                this::mapCourseDraft,
                teacherId
        );
    }

    public List<CourseDraftRecord> findAllDrafts() {
        return jdbcTemplate.query(COURSE_DRAFT_SELECT + """
                        where deleted = 0
                        order by updated_at desc, id desc
                        """,
                this::mapCourseDraft
        );
    }

    public Optional<CourseDraftRecord> findDraftByCourseId(long courseId) {
        List<CourseDraftRecord> rows = jdbcTemplate.query(COURSE_DRAFT_SELECT + """
                        where course_id = ?
                          and deleted = 0
                        order by id desc
                        limit 1
                        """,
                this::mapCourseDraft,
                courseId
        );
        return rows.stream().findFirst();
    }

    public long createCourseDraft(
            long courseId,
            long teacherId,
            long categoryId,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            int status,
            String auditRemark,
            int sourceVersionNo,
            int targetVersionNo,
            boolean hot
    ) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into course_draft(
                                course_id,
                                teacher_id,
                                category_id,
                                title,
                                cover_url,
                                course_type,
                                content_form,
                                price_cent,
                                pay_type,
                                trial_enabled,
                                status,
                                audit_remark,
                                source_version_no,
                                target_version_no,
                                is_hot,
                                created_at,
                                updated_at,
                                deleted,
                                deleted_at
                            )
                            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp, current_timestamp, 0, null)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, courseId);
            statement.setLong(2, teacherId);
            statement.setLong(3, categoryId);
            statement.setString(4, title);
            statement.setString(5, coverUrl);
            statement.setString(6, courseType);
            statement.setString(7, contentForm);
            statement.setInt(8, priceCent);
            statement.setString(9, payType);
            statement.setBoolean(10, trialEnabled);
            statement.setInt(11, status);
            statement.setString(12, auditRemark);
            statement.setInt(13, sourceVersionNo);
            statement.setInt(14, targetVersionNo);
            statement.setBoolean(15, hot);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create course draft");
        }
        return key.longValue();
    }

    public void updateCourseDraft(
            long id,
            long categoryId,
            String title,
            String coverUrl,
            String courseType,
            String contentForm,
            int priceCent,
            String payType,
            boolean trialEnabled,
            boolean hot
    ) {
        jdbcTemplate.update("""
                        update course_draft
                        set category_id = ?,
                            title = ?,
                            cover_url = ?,
                            course_type = ?,
                            content_form = ?,
                            price_cent = ?,
                            pay_type = ?,
                            trial_enabled = ?,
                            is_hot = ?,
                            updated_at = current_timestamp
                        where id = ?
                          and deleted = 0
                        """,
                categoryId,
                title,
                coverUrl,
                courseType,
                contentForm,
                priceCent,
                payType,
                trialEnabled,
                hot,
                id
        );
    }

    public void updateCourseDraftStatus(long id, int status, String auditRemark) {
        jdbcTemplate.update("""
                        update course_draft
                        set status = ?,
                            audit_remark = ?,
                            updated_at = current_timestamp
                        where id = ?
                          and deleted = 0
                        """,
                status,
                auditRemark,
                id
        );
    }

    public void deleteCourseDraft(long id) {
        jdbcTemplate.update("""
                        update course_draft
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ?
                          and deleted = 0
                        """,
                id
        );
    }

    public List<CourseDraftLessonRecord> findDraftLessonsByDraftId(long draftId) {
        return jdbcTemplate.query(COURSE_DRAFT_LESSON_SELECT + """
                        where draft_id = ?
                          and deleted = 0
                        order by sort asc, id asc
                        """,
                this::mapCourseDraftLesson,
                draftId
        );
    }

    public Optional<CourseDraftLessonRecord> findDraftLessonById(long draftId, long lessonId) {
        List<CourseDraftLessonRecord> rows = jdbcTemplate.query(COURSE_DRAFT_LESSON_SELECT + """
                        where draft_id = ?
                          and id = ?
                          and deleted = 0
                        limit 1
                        """,
                this::mapCourseDraftLesson,
                draftId,
                lessonId
        );
        return rows.stream().findFirst();
    }

    public long createDraftLesson(
            long draftId,
            String lessonType,
            String title,
            String mediaUrl,
            String vodVideoId,
            String contentHtml,
            String externalPlatform,
            String externalRef,
            String externalUrl,
            int durationSec,
            int sort,
            int status,
            boolean isTrial
    ) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into course_draft_lesson(
                                draft_id,
                                lesson_type,
                                title,
                                media_url,
                                vod_video_id,
                                content_html,
                                external_platform,
                                external_ref,
                                external_url,
                                duration_sec,
                                sort,
                                status,
                                is_trial,
                                created_at,
                                updated_at,
                                deleted,
                                deleted_at
                            )
                            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp, current_timestamp, 0, null)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, draftId);
            statement.setString(2, lessonType);
            statement.setString(3, title);
            statement.setString(4, mediaUrl);
            statement.setString(5, vodVideoId);
            statement.setString(6, contentHtml);
            statement.setString(7, externalPlatform);
            statement.setString(8, externalRef);
            statement.setString(9, externalUrl);
            statement.setInt(10, durationSec);
            statement.setInt(11, sort);
            statement.setInt(12, status);
            statement.setBoolean(13, isTrial);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create course draft lesson");
        }
        return key.longValue();
    }

    public void updateDraftLesson(
            long lessonId,
            String lessonType,
            String title,
            String mediaUrl,
            String vodVideoId,
            String contentHtml,
            String externalPlatform,
            String externalRef,
            String externalUrl,
            int durationSec,
            int sort,
            int status,
            boolean isTrial
    ) {
        jdbcTemplate.update("""
                        update course_draft_lesson
                        set lesson_type = ?,
                            title = ?,
                            media_url = ?,
                            vod_video_id = ?,
                            content_html = ?,
                            external_platform = ?,
                            external_ref = ?,
                            external_url = ?,
                            duration_sec = ?,
                            sort = ?,
                            status = ?,
                            is_trial = ?,
                            updated_at = current_timestamp
                        where id = ?
                          and deleted = 0
                        """,
                lessonType,
                title,
                mediaUrl,
                vodVideoId,
                contentHtml,
                externalPlatform,
                externalRef,
                externalUrl,
                durationSec,
                sort,
                status,
                isTrial,
                lessonId
        );
    }

    public void deleteDraftLesson(long lessonId) {
        jdbcTemplate.update("""
                        update course_draft_lesson
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ?
                          and deleted = 0
                        """,
                lessonId
        );
    }

    public void deleteDraftLessonsByDraftId(long draftId) {
        jdbcTemplate.update("""
                        update course_draft_lesson
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where draft_id = ?
                          and deleted = 0
                        """,
                draftId
        );
    }

    public long countActiveDraftLessons(long draftId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from course_draft_lesson
                        where draft_id = ?
                          and status = 1
                          and deleted = 0
                        """,
                Long.class,
                draftId
        );
        return total == null ? 0L : total;
    }

    public long countPaidOrdersByCourseId(long courseId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(distinct oi.order_id)
                        from order_item oi
                        join orders o on o.id = oi.order_id
                        where oi.course_id = ?
                          and o.order_status = 1
                          and o.pay_status = 2
                        """,
                Long.class,
                courseId
        );
        return total == null ? 0L : total;
    }

    public long sumPaidAmountByCourseId(long courseId) {
        Long total = jdbcTemplate.queryForObject("""
                        select coalesce(sum(oi.price_cent), 0)
                        from order_item oi
                        join orders o on o.id = oi.order_id
                        where oi.course_id = ?
                          and o.order_status = 1
                          and o.pay_status = 2
                        """,
                Long.class,
                courseId
        );
        return total == null ? 0L : total;
    }

    public long countRecentLearnersByCourseId(long courseId, int days) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(distinct user_id)
                        from course_learning_progress
                        where course_id = ?
                          and deleted = 0
                          and last_learn_at >= ?
                        """,
                Long.class,
                courseId,
                Timestamp.valueOf(LocalDateTime.now().minusDays(Math.max(days, 1)))
        );
        return total == null ? 0L : total;
    }

    private void appendCourseFilter(StringBuilder sql, List<Object> args, Long categoryId, String contentType, String keyword) {
        if (categoryId != null && categoryId > 0) {
            sql.append(" and c.category_id = ? ");
            args.add(categoryId);
        }
        if (contentType != null && !contentType.isBlank()) {
            switch (contentType) {
                case "LIVE" -> sql.append(" and upper(c.course_type) like '%LIVE%' ");
                case "VIDEO" -> sql.append(" and c.content_form = 'VIDEO' and upper(c.course_type) not like '%LIVE%' ");
                case "TEXT", "AUDIO" -> {
                    sql.append(" and c.content_form = ? ");
                    args.add(contentType);
                }
                default -> {
                }
            }
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and (c.title like ? or u.nickname like ?) ");
            String value = "%" + keyword.trim() + "%";
            args.add(value);
            args.add(value);
        }
    }

    private void appendFreeOnlyFilter(StringBuilder sql, String sort) {
        if (!"free".equalsIgnoreCase(sort)) {
            return;
        }
        sql.append(" and (c.price_cent <= 0 or upper(c.pay_type) = 'FREE') ");
    }

    private CourseOverviewRecord mapCourseOverview(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp publishAt = rs.getTimestamp("publish_at");
        Timestamp offShelfApplyAt = rs.getTimestamp("off_shelf_apply_at");
        return new CourseOverviewRecord(
                rs.getLong("id"),
                rs.getLong("teacher_id"),
                rs.getLong("category_id"),
                rs.getString("title"),
                rs.getString("cover_url"),
                rs.getString("course_type"),
                rs.getString("content_form"),
                rs.getInt("price_cent"),
                rs.getString("pay_type"),
                rs.getBoolean("trial_enabled"),
                rs.getInt("status"),
                rs.getInt("sale_status"),
                rs.getInt("current_version_no"),
                publishAt == null ? null : publishAt.toLocalDateTime(),
                rs.getString("audit_remark"),
                rs.getInt("off_shelf_status"),
                rs.getString("off_shelf_reason"),
                rs.getString("off_shelf_audit_remark"),
                offShelfApplyAt == null ? null : offShelfApplyAt.toLocalDateTime(),
                rs.getBoolean("is_hot"),
                rs.getLong("buy_count"),
                rs.getDouble("avg_rating"),
                rs.getInt("review_count"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime(),
                rs.getString("teacher_name"),
                rs.getString("category_name"),
                rs.getInt("lesson_count")
        );
    }

    private CourseLessonRecord mapCourseLesson(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new CourseLessonRecord(
                rs.getLong("id"),
                rs.getLong("course_id"),
                rs.getString("lesson_type"),
                rs.getString("title"),
                rs.getString("media_url"),
                rs.getString("vod_video_id"),
                rs.getString("content_html"),
                rs.getString("external_platform"),
                rs.getString("external_ref"),
                rs.getString("external_url"),
                rs.getInt("duration_sec"),
                rs.getInt("sort"),
                rs.getInt("status"),
                rs.getBoolean("is_trial"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private AdminCourseReviewRecord mapAdminCourseReview(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp offShelfApplyAt = rs.getTimestamp("off_shelf_apply_at");
        Timestamp auditedAt = rs.getTimestamp("audited_at");
        return new AdminCourseReviewRecord(
                rs.getLong("id"),
                rs.getLong("teacher_id"),
                rs.getLong("category_id"),
                rs.getString("title"),
                rs.getString("cover_url"),
                rs.getString("course_type"),
                rs.getString("content_form"),
                rs.getInt("price_cent"),
                rs.getString("pay_type"),
                rs.getBoolean("trial_enabled"),
                rs.getInt("status"),
                rs.getInt("sale_status"),
                rs.getInt("current_version_no"),
                rs.getString("audit_remark"),
                rs.getInt("off_shelf_status"),
                rs.getString("off_shelf_reason"),
                rs.getString("off_shelf_audit_remark"),
                offShelfApplyAt == null ? null : offShelfApplyAt.toLocalDateTime(),
                rs.getBoolean("is_hot"),
                rs.getTimestamp("updated_at").toLocalDateTime(),
                rs.getString("teacher_name"),
                rs.getString("category_name"),
                rs.getInt("lesson_count"),
                rs.getString("audit_action"),
                auditedAt == null ? null : auditedAt.toLocalDateTime()
        );
    }

    private CourseDraftRecord mapCourseDraft(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new CourseDraftRecord(
                rs.getLong("id"),
                rs.getLong("course_id"),
                rs.getLong("teacher_id"),
                rs.getLong("category_id"),
                rs.getString("title"),
                rs.getString("cover_url"),
                rs.getString("course_type"),
                rs.getString("content_form"),
                rs.getInt("price_cent"),
                rs.getString("pay_type"),
                rs.getBoolean("trial_enabled"),
                rs.getInt("status"),
                rs.getString("audit_remark"),
                rs.getInt("source_version_no"),
                rs.getInt("target_version_no"),
                rs.getBoolean("is_hot"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private CourseDraftLessonRecord mapCourseDraftLesson(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new CourseDraftLessonRecord(
                rs.getLong("id"),
                rs.getLong("draft_id"),
                rs.getString("lesson_type"),
                rs.getString("title"),
                rs.getString("media_url"),
                rs.getString("vod_video_id"),
                rs.getString("content_html"),
                rs.getString("external_platform"),
                rs.getString("external_ref"),
                rs.getString("external_url"),
                rs.getInt("duration_sec"),
                rs.getInt("sort"),
                rs.getInt("status"),
                rs.getBoolean("is_trial"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
