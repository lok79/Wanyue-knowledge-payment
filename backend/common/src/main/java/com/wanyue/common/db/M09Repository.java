package com.wanyue.common.db;

import com.wanyue.common.dto.M09Dtos.AdminDashboardOverviewResponse;
import com.wanyue.common.dto.M09Dtos.AdminOrderItem;
import com.wanyue.common.dto.M09Dtos.AdminUserItem;
import com.wanyue.common.dto.M09Dtos.DashboardTrendItem;
import com.wanyue.common.dto.M09Dtos.SystemConfigItem;
import com.wanyue.common.dto.M09Dtos.TeacherIncomeByCourseItem;
import com.wanyue.common.dto.M09Dtos.TeacherIncomeOrderItem;
import com.wanyue.common.dto.M09Dtos.TeacherIncomeTrendItem;
import com.wanyue.common.dto.M09Dtos.TeacherProfileResponse;
import com.wanyue.common.dto.M09Dtos.TeacherStudentItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class M09Repository {
    private final JdbcTemplate jdbcTemplate;

    public M09Repository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<TeacherStudentItem> findTeacherStudents(long teacherId, String keyword, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        args.add(teacherId);
        StringBuilder sql = new StringBuilder("""
                select ca.user_id,
                       u.mobile,
                       u.nickname,
                       u.avatar,
                       ca.course_id,
                       c.title as course_title,
                       ca.bought_at,
                       max(lp.last_learn_at) as last_learn_at,
                       coalesce(max(lp.progress_percent), 0) as max_progress_percent
                from course_access ca
                join course c on c.id = ca.course_id and c.teacher_id = ? and c.deleted = 0
                join users u on u.id = ca.user_id and u.deleted = 0
                left join course_learning_progress lp on lp.user_id = ca.user_id
                    and lp.course_id = ca.course_id
                    and lp.deleted = 0
                where ca.access_status = 1 and ca.deleted = 0
                """);
        appendUserKeyword(sql, args, keyword);
        sql.append("""
                group by ca.user_id, u.mobile, u.nickname, u.avatar, ca.course_id, c.title, ca.bought_at
                order by ca.bought_at desc, ca.id desc
                limit ? offset ?
                """);
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapTeacherStudent, args.toArray());
    }

    public long countTeacherStudents(long teacherId, String keyword) {
        List<Object> args = new ArrayList<>();
        args.add(teacherId);
        StringBuilder sql = new StringBuilder("""
                select count(1)
                from course_access ca
                join course c on c.id = ca.course_id and c.teacher_id = ? and c.deleted = 0
                join users u on u.id = ca.user_id and u.deleted = 0
                where ca.access_status = 1 and ca.deleted = 0
                """);
        appendUserKeyword(sql, args, keyword);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public long sumTeacherRevenue(long teacherId, LocalDateTime since) {
        List<Object> args = new ArrayList<>();
        args.add(teacherId);
        StringBuilder sql = new StringBuilder("""
                select coalesce(sum(oi.price_cent), 0)
                from order_item oi
                join course c on c.id = oi.course_id and c.teacher_id = ? and c.deleted = 0
                join orders o on o.id = oi.order_id
                where o.order_status = 1 and o.pay_status = 2
                """);
        if (since != null) {
            sql.append(" and o.updated_at >= ? ");
            args.add(Timestamp.valueOf(since));
        }
        Number total = jdbcTemplate.queryForObject(sql.toString(), Number.class, args.toArray());
        return total == null ? 0L : total.longValue();
    }

    public long countTeacherPaidOrders(long teacherId) {
        Long total = jdbcTemplate.queryForObject("""
                select count(distinct o.id)
                from orders o
                join order_item oi on oi.order_id = o.id
                join course c on c.id = oi.course_id and c.teacher_id = ? and c.deleted = 0
                where o.order_status = 1 and o.pay_status = 2
                """, Long.class, teacherId);
        return total == null ? 0L : total;
    }

    public long countTeacherPaidStudents(long teacherId) {
        Long total = jdbcTemplate.queryForObject("""
                select count(distinct o.user_id)
                from orders o
                join order_item oi on oi.order_id = o.id
                join course c on c.id = oi.course_id and c.teacher_id = ? and c.deleted = 0
                where o.order_status = 1 and o.pay_status = 2
                """, Long.class, teacherId);
        return total == null ? 0L : total;
    }

    public List<TeacherIncomeByCourseItem> findTeacherIncomeByCourse(long teacherId, int limit) {
        return jdbcTemplate.query("""
                select c.id as course_id,
                       c.title as course_title,
                       count(distinct o.id) as paid_order_count,
                       count(distinct o.user_id) as student_count,
                       coalesce(sum(oi.price_cent), 0) as revenue_cent
                from course c
                left join order_item oi on oi.course_id = c.id
                left join orders o on o.id = oi.order_id and o.order_status = 1 and o.pay_status = 2
                where c.teacher_id = ? and c.deleted = 0
                group by c.id, c.title
                order by revenue_cent desc, c.updated_at desc
                limit ?
                """, (rs, rowNum) -> new TeacherIncomeByCourseItem(
                rs.getLong("course_id"),
                rs.getString("course_title"),
                rs.getLong("paid_order_count"),
                rs.getLong("student_count"),
                rs.getLong("revenue_cent")
        ), teacherId, limit);
    }

    public List<TeacherIncomeOrderItem> findTeacherRecentPaidOrders(long teacherId, int limit) {
        return jdbcTemplate.query("""
                select o.id as order_id,
                       o.order_no,
                       u.nickname,
                       c.title as course_title,
                       oi.price_cent,
                       o.updated_at as paid_at
                from orders o
                join users u on u.id = o.user_id and u.deleted = 0
                join order_item oi on oi.order_id = o.id
                join course c on c.id = oi.course_id and c.teacher_id = ? and c.deleted = 0
                where o.order_status = 1 and o.pay_status = 2
                order by o.updated_at desc, o.id desc
                limit ?
                """, (rs, rowNum) -> new TeacherIncomeOrderItem(
                rs.getLong("order_id"),
                rs.getString("order_no"),
                rs.getString("nickname"),
                rs.getString("course_title"),
                rs.getInt("price_cent"),
                rs.getTimestamp("paid_at").toLocalDateTime()
        ), teacherId, limit);
    }

    public List<TeacherIncomeTrendItem> findTeacherIncomeTrend(long teacherId, int days) {
        return jdbcTemplate.query("""
                select date(o.updated_at) as stat_date,
                       coalesce(sum(oi.price_cent), 0) as revenue_cent,
                       count(distinct o.id) as paid_order_count
                from orders o
                join order_item oi on oi.order_id = o.id
                join course c on c.id = oi.course_id and c.teacher_id = ? and c.deleted = 0
                where o.order_status = 1
                  and o.pay_status = 2
                  and o.updated_at >= date_sub(current_date, interval ? day)
                group by date(o.updated_at)
                order by stat_date asc
                """, (rs, rowNum) -> new TeacherIncomeTrendItem(
                rs.getDate("stat_date").toLocalDate().toString(),
                rs.getLong("revenue_cent"),
                rs.getLong("paid_order_count"),
                0L
        ), teacherId, days);
    }

    public List<TeacherIncomeTrendItem> findPlatformUserRegistrationTrend(int days) {
        return jdbcTemplate.query("""
                select date(created_at) as stat_date,
                       count(1) as new_user_count
                from users
                where deleted = 0
                  and created_at >= date_sub(current_date, interval ? day)
                group by date(created_at)
                order by stat_date asc
                """, (rs, rowNum) -> new TeacherIncomeTrendItem(
                rs.getDate("stat_date").toLocalDate().toString(),
                0L,
                0L,
                rs.getLong("new_user_count")
        ), days);
    }

    public Optional<TeacherProfileResponse> findTeacherProfile(long teacherId) {
        List<TeacherProfileResponse> rows = jdbcTemplate.query("""
                select teacher_id, display_name, avatar_url, intro, tags, updated_at
                from teacher_profile
                where teacher_id = ? and deleted = 0
                limit 1
                """, this::mapTeacherProfile, teacherId);
        return rows.stream().findFirst();
    }

    public void upsertTeacherProfile(long teacherId, String displayName, String avatarUrl, String intro, String tags) {
        jdbcTemplate.update("""
                insert into teacher_profile(teacher_id, display_name, avatar_url, intro, tags, created_at, updated_at, deleted, deleted_at)
                values (?, ?, ?, ?, ?, current_timestamp, current_timestamp, 0, null)
                on duplicate key update
                    display_name = values(display_name),
                    avatar_url = values(avatar_url),
                    intro = values(intro),
                    tags = values(tags),
                    deleted = 0,
                    deleted_at = null,
                    updated_at = current_timestamp
                """, teacherId, displayName, avatarUrl, intro, tags);
    }

    public List<AdminUserItem> findAdminUsers(String keyword, String roleType, Integer status, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                select id, mobile, nickname, avatar, role_type, teacher_auth_status, status, last_login_at, created_at
                from users
                where deleted = 0
                """);
        appendAdminUserFilter(sql, args, keyword, roleType, status);
        sql.append(" order by created_at desc, id desc limit ? offset ? ");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapAdminUser, args.toArray());
    }

    public long countAdminUsers(String keyword, String roleType, Integer status) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("select count(1) from users where deleted = 0 ");
        appendAdminUserFilter(sql, args, keyword, roleType, status);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public void updateUserStatus(long userId, int status) {
        jdbcTemplate.update("""
                update users
                set status = ?,
                    updated_at = current_timestamp
                where id = ? and deleted = 0
                """, status, userId);
    }

    public List<AdminOrderItem> findAdminOrders(String keyword, Integer orderStatus, Integer refundAuditStatus, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                select o.id,
                       o.order_no,
                       o.user_id,
                       u.mobile,
                       u.nickname,
                       o.order_status,
                       o.pay_status,
                       o.total_amount_cent,
                       o.pay_amount_cent,
                       count(oi.id) as course_count,
                       group_concat(oi.course_title order by oi.id separator ' / ') as course_titles,
                       ra.id as refund_apply_id,
                       ra.reason_code as refund_reason_code,
                       coalesce(ra.audit_status, 0) as refund_audit_status,
                       coalesce(ra.refund_status, 0) as refund_status,
                       ra.audit_remark as refund_audit_remark,
                       ra.fail_reason as refund_fail_reason,
                       ra.applied_at as refund_applied_at,
                       ra.updated_at as refund_updated_at,
                       o.created_at,
                       o.updated_at
                from orders o
                join users u on u.id = o.user_id and u.deleted = 0
                left join order_item oi on oi.order_id = o.id
                left join (
                    select current.*
                    from refund_apply current
                    join (
                        select order_id, max(id) as latest_id
                        from refund_apply
                        where deleted = 0
                        group by order_id
                    ) latest on latest.latest_id = current.id
                    where current.deleted = 0
                ) ra on ra.order_id = o.id
                where 1 = 1
                """);
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and (o.order_no like ? or u.mobile like ? or u.nickname like ?) ");
            String value = "%" + keyword.trim() + "%";
            args.add(value);
            args.add(value);
            args.add(value);
        }
        if (orderStatus != null) {
            sql.append(" and o.order_status = ? ");
            args.add(orderStatus);
        }
        if (refundAuditStatus != null) {
            sql.append(" and coalesce(ra.audit_status, 0) = ? ");
            args.add(refundAuditStatus);
        }
        sql.append("""
                group by o.id, o.order_no, o.user_id, u.mobile, u.nickname, o.order_status, o.pay_status,
                         o.total_amount_cent, o.pay_amount_cent, ra.id, ra.reason_code, ra.audit_status, ra.refund_status,
                         ra.audit_remark, ra.fail_reason, ra.applied_at, ra.updated_at, o.created_at, o.updated_at
                order by case when coalesce(ra.audit_status, 0) = 1 then 0 else 1 end,
                         coalesce(ra.applied_at, o.created_at) desc,
                         o.id desc
                limit ? offset ?
                """);
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapAdminOrder, args.toArray());
    }

    public long countAdminOrders(String keyword, Integer orderStatus, Integer refundAuditStatus) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                select count(1)
                from orders o
                join users u on u.id = o.user_id and u.deleted = 0
                left join (
                    select current.*
                    from refund_apply current
                    join (
                        select order_id, max(id) as latest_id
                        from refund_apply
                        where deleted = 0
                        group by order_id
                    ) latest on latest.latest_id = current.id
                    where current.deleted = 0
                ) ra on ra.order_id = o.id
                where 1 = 1
                """);
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and (o.order_no like ? or u.mobile like ? or u.nickname like ?) ");
            String value = "%" + keyword.trim() + "%";
            args.add(value);
            args.add(value);
            args.add(value);
        }
        if (orderStatus != null) {
            sql.append(" and o.order_status = ? ");
            args.add(orderStatus);
        }
        if (refundAuditStatus != null) {
            sql.append(" and coalesce(ra.audit_status, 0) = ? ");
            args.add(refundAuditStatus);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<SystemConfigItem> findSystemConfigs() {
        return jdbcTemplate.query("""
                select config_key, config_value, remark, updated_at
                from system_config
                where deleted = 0
                order by config_key asc
                """, this::mapSystemConfig);
    }

    public Optional<SystemConfigItem> findSystemConfigByKey(String key) {
        List<SystemConfigItem> list = jdbcTemplate.query("""
                select config_key, config_value, remark, updated_at
                from system_config
                where config_key = ? and deleted = 0
                limit 1
                """, this::mapSystemConfig, key);
        return list.stream().findFirst();
    }

    public void upsertSystemConfig(String key, String value, String remark, long updatedBy) {
        jdbcTemplate.update("""
                insert into system_config(config_key, config_value, remark, updated_by, created_at, updated_at, deleted, deleted_at)
                values (?, ?, ?, ?, current_timestamp, current_timestamp, 0, null)
                on duplicate key update
                    config_value = values(config_value),
                    remark = values(remark),
                    updated_by = values(updated_by),
                    deleted = 0,
                    deleted_at = null,
                    updated_at = current_timestamp
                """, key, value, remark, updatedBy);
    }

    public AdminDashboardOverviewResponse getDashboardOverview() {
        return new AdminDashboardOverviewResponse(
                scalar("select count(1) from users where deleted = 0"),
                scalar("select count(1) from users where role_type = 'TEACHER' and teacher_auth_status = 2 and deleted = 0"),
                scalar("select count(1) from course where deleted = 0"),
                scalar("""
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
                        """),
                scalar("select count(1) from teacher_auth_apply where status = 1 and deleted = 0"),
                scalar("select count(1) from orders where order_status = 1 and pay_status = 2"),
                scalar("select coalesce(sum(pay_amount_cent), 0) from orders where order_status = 1 and pay_status = 2"),
                scalar("select coalesce(sum(pay_amount_cent), 0) from orders where order_status = 1 and pay_status = 2 and date(updated_at) = current_date"),
                scalar("select count(1) from news_article where deleted = 0"),
                findRevenueTrend()
        );
    }

    private List<DashboardTrendItem> findRevenueTrend() {
        return mergeDashboardTrend(
                jdbcTemplate.query("""
                select date(updated_at) as stat_date,
                       coalesce(sum(pay_amount_cent), 0) as revenue_cent,
                       count(1) as paid_order_count
                from orders
                where order_status = 1
                  and pay_status = 2
                  and updated_at >= date_sub(current_date, interval 6 day)
                group by date(updated_at)
                order by stat_date asc
                """, (rs, rowNum) -> new DashboardTrendItem(
                rs.getDate("stat_date").toLocalDate().toString(),
                rs.getLong("revenue_cent"),
                rs.getLong("paid_order_count"),
                0L
        )),
                jdbcTemplate.query("""
                select date(created_at) as stat_date,
                       count(1) as new_user_count
                from users
                where deleted = 0
                  and created_at >= date_sub(current_date, interval 6 day)
                group by date(created_at)
                order by stat_date asc
                """, (rs, rowNum) -> new DashboardTrendItem(
                rs.getDate("stat_date").toLocalDate().toString(),
                0L,
                0L,
                rs.getLong("new_user_count")
        ))
        );
    }

    private List<DashboardTrendItem> mergeDashboardTrend(
            List<DashboardTrendItem> revenueTrend,
            List<DashboardTrendItem> newUserTrend
    ) {
        Map<String, DashboardTrendItem> merged = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        for (int offset = 6; offset >= 0; offset--) {
            String date = today.minusDays(offset).toString();
            merged.put(date, new DashboardTrendItem(date, 0L, 0L, 0L));
        }
        for (DashboardTrendItem item : revenueTrend) {
            DashboardTrendItem current = merged.getOrDefault(item.date(), new DashboardTrendItem(item.date(), 0L, 0L, 0L));
            merged.put(item.date(), new DashboardTrendItem(
                    item.date(),
                    item.revenueCent(),
                    item.paidOrderCount(),
                    current.newUserCount()
            ));
        }
        for (DashboardTrendItem item : newUserTrend) {
            DashboardTrendItem current = merged.getOrDefault(item.date(), new DashboardTrendItem(item.date(), 0L, 0L, 0L));
            merged.put(item.date(), new DashboardTrendItem(
                    item.date(),
                    current.revenueCent(),
                    current.paidOrderCount(),
                    item.newUserCount()
            ));
        }
        return List.copyOf(merged.values());
    }

    private long scalar(String sql) {
        Number value = jdbcTemplate.queryForObject(sql, Number.class);
        return value == null ? 0L : value.longValue();
    }

    private void appendUserKeyword(StringBuilder sql, List<Object> args, String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and (u.mobile like ? or u.nickname like ? or c.title like ?) ");
            String value = "%" + keyword.trim() + "%";
            args.add(value);
            args.add(value);
            args.add(value);
        }
    }

    private void appendAdminUserFilter(StringBuilder sql, List<Object> args, String keyword, String roleType, Integer status) {
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" and (mobile like ? or nickname like ?) ");
            String value = "%" + keyword.trim() + "%";
            args.add(value);
            args.add(value);
        }
        if (roleType != null && !roleType.isBlank()) {
            sql.append(" and role_type = ? ");
            args.add(roleType.trim());
        }
        if (status != null) {
            sql.append(" and status = ? ");
            args.add(status);
        }
    }

    private TeacherStudentItem mapTeacherStudent(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp lastLearnAt = rs.getTimestamp("last_learn_at");
        return new TeacherStudentItem(
                rs.getLong("user_id"),
                rs.getString("mobile"),
                rs.getString("nickname"),
                rs.getString("avatar"),
                rs.getLong("course_id"),
                rs.getString("course_title"),
                rs.getTimestamp("bought_at").toLocalDateTime(),
                lastLearnAt == null ? null : lastLearnAt.toLocalDateTime(),
                rs.getInt("max_progress_percent")
        );
    }

    private TeacherProfileResponse mapTeacherProfile(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new TeacherProfileResponse(
                rs.getLong("teacher_id"),
                rs.getString("display_name"),
                rs.getString("avatar_url"),
                rs.getString("intro"),
                rs.getString("tags"),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private AdminUserItem mapAdminUser(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp lastLoginAt = rs.getTimestamp("last_login_at");
        return new AdminUserItem(
                rs.getLong("id"),
                rs.getString("mobile"),
                rs.getString("nickname"),
                rs.getString("avatar"),
                rs.getString("role_type"),
                rs.getInt("teacher_auth_status"),
                rs.getInt("status"),
                lastLoginAt == null ? null : lastLoginAt.toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    private AdminOrderItem mapAdminOrder(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new AdminOrderItem(
                rs.getLong("id"),
                rs.getString("order_no"),
                rs.getLong("user_id"),
                rs.getString("mobile"),
                rs.getString("nickname"),
                rs.getInt("order_status"),
                rs.getInt("pay_status"),
                rs.getInt("total_amount_cent"),
                rs.getInt("pay_amount_cent"),
                rs.getInt("course_count"),
                rs.getString("course_titles"),
                getLongOrNull(rs, "refund_apply_id"),
                rs.getString("refund_reason_code"),
                rs.getInt("refund_audit_status"),
                rs.getInt("refund_status"),
                rs.getString("refund_audit_remark"),
                rs.getString("refund_fail_reason"),
                toLocalDateTime(rs.getTimestamp("refund_applied_at")),
                toLocalDateTime(rs.getTimestamp("refund_updated_at")),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private Long getLongOrNull(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).longValue();
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private SystemConfigItem mapSystemConfig(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new SystemConfigItem(
                rs.getString("config_key"),
                rs.getString("config_value"),
                rs.getString("remark"),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
