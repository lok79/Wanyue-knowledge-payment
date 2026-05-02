package com.wanyue.common.db;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;

@Component
public class DatabaseMigrator implements ApplicationRunner {
    private final JdbcTemplate jdbcTemplate;

    public DatabaseMigrator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        ensureColumnExists(
                "users",
                "teacher_auth_status",
                "alter table users add column teacher_auth_status tinyint not null default 0 after role_type"
        );
        ensureColumnExists(
                "users",
                "profile_tags",
                "alter table users add column profile_tags text after address_detail"
        );
        ensureColumnExists(
                "users",
                "custom_tags",
                "alter table users add column custom_tags text after profile_tags"
        );
        ensureColumnExists(
                "users",
                "onboarding_completed",
                "alter table users add column onboarding_completed tinyint not null default 0 after custom_tags"
        );
        ensureColumnExists(
                "users",
                "birth_date",
                "alter table users add column birth_date date after address_detail"
        );
        ensureColumnExists(
                "users",
                "ai_avatar_credit",
                "alter table users add column ai_avatar_credit int not null default 0 after onboarding_completed"
        );
        ensureLogicalDeleteColumns(
                "users",
                "alter table users add column deleted tinyint not null default 0 after updated_at",
                "alter table users add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "user_auth_bind",
                "alter table user_auth_bind add column deleted tinyint not null default 0 after created_at",
                "alter table user_auth_bind add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "user_token",
                "alter table user_token add column deleted tinyint not null default 0 after created_at",
                "alter table user_token add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "sms_verification_code",
                "alter table sms_verification_code add column deleted tinyint not null default 0 after created_at",
                "alter table sms_verification_code add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "teacher_auth_apply",
                "alter table teacher_auth_apply add column deleted tinyint not null default 0 after updated_at",
                "alter table teacher_auth_apply add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "course_category",
                "alter table course_category add column deleted tinyint not null default 0 after updated_at",
                "alter table course_category add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "course",
                "alter table course add column deleted tinyint not null default 0 after updated_at",
                "alter table course add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "course_lesson",
                "alter table course_lesson add column deleted tinyint not null default 0 after updated_at",
                "alter table course_lesson add column deleted_at datetime after deleted"
        );
        ensureColumnExists(
                "course_lesson",
                "vod_video_id",
                "alter table course_lesson add column vod_video_id varchar(64) after media_url"
        );
        ensureColumnExists(
                "course_learning_progress",
                "last_position_sec",
                "alter table course_learning_progress add column last_position_sec int not null default 0 after progress_percent"
        );
        ensureColumnExists(
                "course_learning_progress",
                "watched_seconds",
                "alter table course_learning_progress add column watched_seconds int not null default 0 after last_position_sec"
        );
        ensureColumnExists(
                "course_learning_progress",
                "coverage_percent",
                "alter table course_learning_progress add column coverage_percent tinyint not null default 0 after watched_seconds"
        );
        ensureColumnExists(
                "course_learning_progress",
                "watched_ranges",
                "alter table course_learning_progress add column watched_ranges mediumtext after coverage_percent"
        );
        ensureColumnExists(
                "course_lesson",
                "external_platform",
                "alter table course_lesson add column external_platform varchar(32) after content_html"
        );
        ensureColumnExists(
                "course_lesson",
                "external_ref",
                "alter table course_lesson add column external_ref varchar(120) after external_platform"
        );
        ensureColumnExists(
                "course_lesson",
                "external_url",
                "alter table course_lesson add column external_url varchar(500) after external_ref"
        );
        ensureColumnExists(
                "course_lesson",
                "is_trial",
                "alter table course_lesson add column is_trial tinyint not null default 0 after status"
        );
        ensureColumnExists(
                "course",
                "off_shelf_status",
                "alter table course add column off_shelf_status tinyint not null default 0 after audit_remark"
        );
        ensureColumnExists(
                "course",
                "sale_status",
                "alter table course add column sale_status tinyint not null default 1 after status"
        );
        ensureColumnExists(
                "course",
                "current_version_no",
                "alter table course add column current_version_no int not null default 1 after sale_status"
        );
        ensureColumnExists(
                "course",
                "off_shelf_reason",
                "alter table course add column off_shelf_reason varchar(500) after off_shelf_status"
        );
        ensureColumnExists(
                "course",
                "off_shelf_audit_remark",
                "alter table course add column off_shelf_audit_remark varchar(500) after off_shelf_reason"
        );
        ensureColumnExists(
                "course",
                "off_shelf_apply_at",
                "alter table course add column off_shelf_apply_at datetime after off_shelf_audit_remark"
        );
        ensureLogicalDeleteColumns(
                "cart_item",
                "alter table cart_item add column deleted tinyint not null default 0 after updated_at",
                "alter table cart_item add column deleted_at datetime after deleted"
        );
        ensureColumnExists(
                "course_access",
                "created_at",
                "alter table course_access add column created_at datetime not null default current_timestamp after bought_at"
        );
        ensureColumnExists(
                "course_access",
                "updated_at",
                "alter table course_access add column updated_at datetime not null default current_timestamp after created_at"
        );
        ensureLogicalDeleteColumns(
                "course_access",
                "alter table course_access add column deleted tinyint not null default 0 after updated_at",
                "alter table course_access add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "live_room",
                "alter table live_room add column deleted tinyint not null default 0 after updated_at",
                "alter table live_room add column deleted_at datetime after deleted"
        );
        ensureColumnExists(
                "live_room",
                "cover_url",
                "alter table live_room add column cover_url varchar(255) after title"
        );
        ensureColumnAllowsNull(
                "live_room",
                "course_id",
                "alter table live_room modify column course_id bigint null"
        );
        ensureColumnExists(
                "live_room",
                "summary",
                "alter table live_room add column summary varchar(500) after cover_url"
        );
        ensureColumnExists(
                "live_room",
                "access_type",
                "alter table live_room add column access_type varchar(32) not null default 'PUBLIC' after summary"
        );
        ensureColumnExists(
                "live_room",
                "square_visible",
                "alter table live_room add column square_visible tinyint not null default 1 after access_type"
        );
        ensureColumnExists(
                "live_room",
                "actual_start_time",
                "alter table live_room add column actual_start_time datetime after end_time"
        );
        ensureColumnExists(
                "live_room",
                "actual_end_time",
                "alter table live_room add column actual_end_time datetime after actual_start_time"
        );
        ensureColumnExists(
                "live_room",
                "push_url",
                "alter table live_room add column push_url varchar(500) after live_status"
        );
        ensureColumnExists(
                "live_room",
                "play_url",
                "alter table live_room add column play_url varchar(500) after push_url"
        );
        ensureColumnExists(
                "live_room",
                "replay_url",
                "alter table live_room add column replay_url varchar(500) after play_url"
        );
        ensureLogicalDeleteColumns(
                "live_mock_chat",
                "alter table live_mock_chat add column deleted tinyint not null default 0 after updated_at",
                "alter table live_mock_chat add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "live_mock_replay",
                "alter table live_mock_replay add column deleted tinyint not null default 0 after updated_at",
                "alter table live_mock_replay add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "live_reservation",
                "alter table live_reservation add column deleted tinyint not null default 0 after updated_at",
                "alter table live_reservation add column deleted_at datetime after deleted"
        );
        ensureColumnExists(
                "user_message",
                "biz_id",
                "alter table user_message add column biz_id bigint after biz_type"
        );
        ensureLogicalDeleteColumns(
                "course_draft",
                "alter table course_draft add column deleted tinyint not null default 0 after updated_at",
                "alter table course_draft add column deleted_at datetime after deleted"
        );
        ensureLogicalDeleteColumns(
                "course_draft_lesson",
                "alter table course_draft_lesson add column deleted tinyint not null default 0 after updated_at",
                "alter table course_draft_lesson add column deleted_at datetime after deleted"
        );
        ensureColumnExists(
                "user_report",
                "appeal_status",
                "alter table user_report add column appeal_status tinyint not null default 0 after handled_at"
        );
        ensureColumnExists(
                "user_report",
                "appeal_content",
                "alter table user_report add column appeal_content varchar(1000) after appeal_status"
        );
        ensureColumnExists(
                "user_report",
                "appeal_evidence_urls",
                "alter table user_report add column appeal_evidence_urls text after appeal_content"
        );
        ensureColumnExists(
                "user_report",
                "appeal_submitted_at",
                "alter table user_report add column appeal_submitted_at datetime after appeal_evidence_urls"
        );
        ensureColumnExists(
                "user_report",
                "target_teacher_name_snapshot",
                "alter table user_report add column target_teacher_name_snapshot varchar(80) after appeal_submitted_at"
        );
        ensureColumnExists(
                "user_report",
                "target_course_title_snapshot",
                "alter table user_report add column target_course_title_snapshot varchar(120) after target_teacher_name_snapshot"
        );
        ensureColumnExists(
                "user_report",
                "reporter_nickname_snapshot",
                "alter table user_report add column reporter_nickname_snapshot varchar(80) after target_course_title_snapshot"
        );
        ensureLogicalDeleteColumns(
                "user_report",
                "alter table user_report add column deleted tinyint not null default 0 after updated_at",
                "alter table user_report add column deleted_at datetime after deleted"
        );
        ensureColumnDataType(
                "system_config",
                "config_value",
                "text",
                "alter table system_config modify column config_value text not null"
        );
        ensureColumnExists("course", "avg_rating",
                "alter table course add column avg_rating decimal(2,1) not null default 0 after buy_count");
        ensureColumnExists("course", "review_count",
                "alter table course add column review_count int not null default 0 after avg_rating");

        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath*:db/*.sql");
        Arrays.sort(resources, Comparator.comparing(Resource::getFilename, Comparator.nullsLast(String::compareTo)));
        for (Resource resource : resources) {
            String sql = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
            for (String statement : sql.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isBlank()) {
                    jdbcTemplate.execute(trimmed);
                }
            }
        }
    }

    private void ensureColumnExists(String tableName, String columnName, String ddl) {
        if (!tableExists(tableName)) {
            return;
        }
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from information_schema.columns
                        where table_schema = database()
                          and table_name = ?
                          and column_name = ?
                        """,
                Integer.class,
                tableName,
                columnName
        );
        if (count == null || count == 0) {
            jdbcTemplate.execute(ddl);
        }
    }

    private boolean tableExists(String tableName) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from information_schema.tables
                        where table_schema = database()
                          and table_name = ?
                        """,
                Integer.class,
                tableName
        );
        return count != null && count > 0;
    }

    private void ensureLogicalDeleteColumns(String tableName, String deletedDdl, String deletedAtDdl) {
        ensureColumnExists(tableName, "deleted", deletedDdl);
        ensureColumnExists(tableName, "deleted_at", deletedAtDdl);
    }

    private void ensureColumnAllowsNull(String tableName, String columnName, String ddl) {
        if (!tableExists(tableName)) {
            return;
        }
        String nullable = jdbcTemplate.queryForObject("""
                        select is_nullable
                        from information_schema.columns
                        where table_schema = database()
                          and table_name = ?
                          and column_name = ?
                        """,
                String.class,
                tableName,
                columnName
        );
        if ("NO".equalsIgnoreCase(nullable)) {
            jdbcTemplate.execute(ddl);
        }
    }

    private void ensureColumnDataType(String tableName, String columnName, String expectedDataType, String ddl) {
        if (!tableExists(tableName)) {
            return;
        }
        String dataType = jdbcTemplate.queryForObject("""
                        select data_type
                        from information_schema.columns
                        where table_schema = database()
                          and table_name = ?
                          and column_name = ?
                        """,
                String.class,
                tableName,
                columnName
        );
        if (dataType == null || !expectedDataType.equalsIgnoreCase(dataType)) {
            jdbcTemplate.execute(ddl);
        }
    }
}
