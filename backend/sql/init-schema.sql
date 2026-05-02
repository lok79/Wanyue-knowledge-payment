-- Wanyue Knowledge Payment schema initialization script
-- Creates database and tables only. No seed data is inserted.

CREATE DATABASE IF NOT EXISTS wanyue_knowledge_payment
DEFAULT CHARACTER SET utf8mb4
DEFAULT COLLATE utf8mb4_unicode_ci;

USE wanyue_knowledge_payment;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m01-schema.sql
-- ============================================================================

create table if not exists users (
    id bigint primary key auto_increment,
    mobile varchar(20) unique,
    password_hash varchar(255),
    nickname varchar(64) not null,
    avatar varchar(255),
    gender tinyint not null default 0,
    province varchar(64),
    city varchar(64),
    district varchar(64),
    address_detail varchar(255),
    birth_date date,
    profile_tags text,
    custom_tags text,
    onboarding_completed tinyint not null default 0,
    ai_avatar_credit int not null default 0,
    role_type varchar(20) not null default 'STUDENT',
    status tinyint not null default 1,
    last_login_at datetime,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime
)
;

create table if not exists user_auth_bind (
    id bigint primary key auto_increment,
    user_id bigint not null,
    auth_type varchar(20) not null,
    open_id varchar(128) not null,
    union_id varchar(128),
    created_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_user_auth_open (auth_type, open_id)
)
;

create table if not exists user_token (
    id bigint primary key auto_increment,
    user_id bigint not null,
    access_token varchar(512) not null,
    refresh_token varchar(512) not null,
    expire_at datetime not null,
    created_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_user_token_access (access_token),
    unique key uk_user_token_refresh (refresh_token)
)
;

create table if not exists audit_log (
    id bigint primary key auto_increment,
    operator_id bigint,
    action varchar(64) not null,
    target_type varchar(64) not null,
    target_id varchar(64),
    before_json text,
    after_json text,
    request_id varchar(64),
    created_at datetime not null default current_timestamp
)
;

create table if not exists sms_verification_code (
    id bigint primary key auto_increment,
    mobile varchar(20) not null,
    biz_type varchar(32) not null,
    code_hash varchar(255) not null,
    expires_at datetime not null,
    cooldown_until datetime not null,
    used_at datetime,
    created_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_sms_code_mobile_biz (mobile, biz_type, created_at)
)
;

create table if not exists sms_send_log (
    id bigint primary key auto_increment,
    mobile_masked varchar(32) not null,
    biz_type varchar(32) not null,
    provider varchar(32) not null,
    status varchar(20) not null,
    error_code varchar(64),
    error_message varchar(255),
    created_at datetime not null default current_timestamp
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m02-schema.sql
-- ============================================================================

create table if not exists teacher_auth_apply (
    id bigint primary key auto_increment,
    user_id bigint not null,
    real_name varchar(64) not null,
    intro varchar(1000) not null,
    cert_files varchar(2000) not null,
    status tinyint not null default 1,
    audit_remark varchar(500),
    audited_by bigint,
    audited_at datetime,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_teacher_auth_user (user_id),
    index idx_teacher_auth_status (status),
    index idx_teacher_auth_created (created_at)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m03-schema.sql
-- ============================================================================

create table if not exists course_category (
    id bigint primary key auto_increment,
    parent_id bigint not null default 0,
    name varchar(64) not null,
    sort int not null default 0,
    status tinyint not null default 1,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_course_category_parent_name (parent_id, name),
    index idx_course_category_status_sort (status, sort, id)
)
;

create table if not exists course (
    id bigint primary key auto_increment,
    teacher_id bigint not null,
    category_id bigint not null,
    title varchar(120) not null,
    cover_url varchar(255) not null,
    course_type varchar(32) not null,
    content_form varchar(32) not null,
    price_cent int not null default 0,
    pay_type varchar(20) not null default 'FREE',
    trial_enabled tinyint not null default 0,
    status tinyint not null default 1,
    sale_status tinyint not null default 1,
    current_version_no int not null default 1,
    publish_at datetime,
    audit_remark varchar(500),
    off_shelf_status tinyint not null default 0,
    off_shelf_reason varchar(500),
    off_shelf_audit_remark varchar(500),
    off_shelf_apply_at datetime,
    is_hot tinyint not null default 0,
    buy_count bigint not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_course_teacher_updated (teacher_id, updated_at desc),
    index idx_course_status_publish (status, publish_at desc, id desc),
    index idx_course_category_status (category_id, status, id desc)
)
;

create table if not exists course_lesson (
    id bigint primary key auto_increment,
    course_id bigint not null,
    lesson_type varchar(20) not null,
    title varchar(120) not null,
    media_url varchar(255),
    vod_video_id varchar(64),
    content_html text,
    external_platform varchar(32),
    external_ref varchar(120),
    external_url varchar(500),
    duration_sec int not null default 0,
    sort int not null default 0,
    status tinyint not null default 1,
    is_trial tinyint not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_course_lesson_course_sort (course_id, sort, id)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m04-schema.sql
-- ============================================================================

create table if not exists cart_item (
    id bigint primary key auto_increment,
    user_id bigint not null,
    course_id bigint not null,
    selected tinyint not null default 1,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_cart_item_user_course (user_id, course_id),
    index idx_cart_item_user_updated (user_id, updated_at desc, id desc)
)
;

create table if not exists orders (
    id bigint primary key auto_increment,
    order_no varchar(40) not null,
    user_id bigint not null,
    order_status tinyint not null default 0,
    total_amount_cent int not null default 0,
    pay_amount_cent int not null default 0,
    pay_status tinyint not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    unique key uk_orders_order_no (order_no),
    index idx_orders_user_updated (user_id, updated_at desc, id desc),
    index idx_orders_status_created (order_status, created_at, id)
)
;

create table if not exists order_item (
    id bigint primary key auto_increment,
    order_id bigint not null,
    course_id bigint not null,
    course_title varchar(120) not null,
    price_cent int not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    index idx_order_item_order (order_id, id)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m05-schema.sql
-- ============================================================================

create table if not exists payment_record (
    id bigint primary key auto_increment,
    order_no varchar(40) not null,
    pay_no varchar(64) not null,
    third_trade_no varchar(80),
    channel tinyint not null,
    amount_cent int not null default 0,
    pay_status tinyint not null default 1,
    callback_payload text,
    callback_at datetime,
    created_at datetime not null default current_timestamp,
    unique key uk_payment_record_pay_no (pay_no),
    unique key uk_payment_record_third_trade_no (third_trade_no),
    index idx_payment_record_order_no (order_no, id),
    index idx_payment_record_status (pay_status, created_at)
)
;

create table if not exists course_access (
    id bigint primary key auto_increment,
    user_id bigint not null,
    course_id bigint not null,
    order_id bigint not null,
    access_status tinyint not null default 1,
    bought_at datetime not null default current_timestamp,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_course_access_user_course (user_id, course_id),
    index idx_course_access_user (user_id, access_status, bought_at desc),
    index idx_course_access_order (order_id)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m06-schema.sql
-- ============================================================================

create table if not exists course_learning_progress (
    id bigint primary key auto_increment,
    user_id bigint not null,
    course_id bigint not null,
    lesson_id bigint not null,
    progress_sec int not null default 0,
    progress_percent tinyint not null default 0,
    last_position_sec int not null default 0,
    watched_seconds int not null default 0,
    coverage_percent tinyint not null default 0,
    watched_ranges mediumtext,
    last_learn_at datetime not null default current_timestamp,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_course_learning_progress_user_lesson (user_id, lesson_id),
    index idx_course_learning_progress_course (user_id, course_id, last_learn_at),
    index idx_course_learning_progress_lesson (lesson_id, user_id)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m07-schema.sql
-- ============================================================================

create table if not exists course_favorite (
    id bigint primary key auto_increment,
    user_id bigint not null,
    course_id bigint not null,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_course_favorite_user_course (user_id, course_id),
    index idx_course_favorite_course (course_id, user_id),
    index idx_course_favorite_user_time (user_id, updated_at desc)
)
;

create table if not exists course_comment (
    id bigint primary key auto_increment,
    course_id bigint not null,
    user_id bigint not null,
    content varchar(1000) not null,
    status tinyint not null default 1,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_course_comment_course_time (course_id, status, created_at desc),
    index idx_course_comment_user_time (user_id, created_at desc)
)
;

create table if not exists user_follow (
    id bigint primary key auto_increment,
    user_id bigint not null,
    target_user_id bigint not null,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_user_follow_user_target (user_id, target_user_id),
    index idx_user_follow_target (target_user_id, user_id)
)
;

create table if not exists user_message (
    id bigint primary key auto_increment,
    user_id bigint not null,
    biz_type varchar(32) not null,
    biz_id bigint,
    title varchar(200) not null,
    content varchar(1000) not null,
    is_read tinyint not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_user_message_user_read_time (user_id, is_read, created_at desc),
    index idx_user_message_biz (biz_type, created_at desc)
)
;

create table if not exists news_article (
    id bigint primary key auto_increment,
    title varchar(200) not null,
    summary varchar(500),
    cover_url varchar(255),
    content_html longtext not null,
    status tinyint not null default 0,
    publish_at datetime,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_news_article_status_publish (status, publish_at desc, id desc),
    index idx_news_article_title (title)
)
;

create table if not exists user_feedback (
    id bigint primary key auto_increment,
    user_id bigint not null,
    content varchar(1000) not null,
    image_urls varchar(2000),
    status tinyint not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_user_feedback_user_time (user_id, created_at desc),
    index idx_user_feedback_status_time (status, created_at desc)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m08-schema.sql
-- ============================================================================

create table if not exists live_room (
    id bigint primary key auto_increment,
    course_id bigint,
    teacher_id bigint not null,
    title varchar(120) not null,
    cover_url varchar(255),
    summary varchar(500),
    access_type varchar(32) not null default 'PUBLIC',
    square_visible tinyint not null default 1,
    start_time datetime not null,
    end_time datetime,
    actual_start_time datetime,
    actual_end_time datetime,
    live_status tinyint not null default 0,
    push_url varchar(500),
    play_url varchar(500),
    replay_url varchar(500),
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_live_room_course (course_id, live_status, start_time),
    index idx_live_room_teacher_created (teacher_id, created_at desc),
    index idx_live_room_status_start (live_status, start_time),
    index idx_live_room_square (square_visible, access_type, live_status, start_time)
)
;

create table if not exists live_mock_chat (
    id bigint primary key auto_increment,
    room_id bigint not null,
    nickname varchar(64) not null,
    content varchar(500) not null,
    sort int not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_live_mock_chat_room_sort (room_id, sort, id)
)
;

create table if not exists live_mock_replay (
    id bigint primary key auto_increment,
    room_id bigint not null,
    replay_title varchar(120) not null,
    cover_url varchar(255),
    jump_url varchar(500),
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_live_mock_replay_room (room_id)
)
;

create table if not exists live_reservation (
    id bigint primary key auto_increment,
    room_id bigint not null,
    user_id bigint not null,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_live_reservation_room_user (room_id, user_id),
    index idx_live_reservation_user (user_id, created_at desc),
    index idx_live_reservation_room (room_id, created_at desc)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m09-schema.sql
-- ============================================================================

create table if not exists teacher_profile (
    id bigint primary key auto_increment,
    teacher_id bigint not null,
    display_name varchar(64) not null,
    avatar_url varchar(255),
    intro varchar(1000),
    tags varchar(500),
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_teacher_profile_teacher (teacher_id),
    index idx_teacher_profile_updated (updated_at desc, id desc)
)
;

create table if not exists system_config (
    id bigint primary key auto_increment,
    config_key varchar(100) not null,
    config_value text not null,
    remark varchar(500),
    updated_by bigint,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_system_config_key (config_key)
)
;

create table if not exists dashboard_stat_daily (
    id bigint primary key auto_increment,
    stat_date date not null,
    user_count bigint not null default 0,
    teacher_count bigint not null default 0,
    course_count bigint not null default 0,
    paid_order_count bigint not null default 0,
    revenue_cent bigint not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    unique key uk_dashboard_stat_date (stat_date)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m10-schema.sql
-- ============================================================================

create table if not exists refund_apply (
    id bigint primary key auto_increment,
    order_id bigint not null,
    order_no varchar(40) not null,
    user_id bigint not null,
    reason_code varchar(32) not null,
    audit_status tinyint not null default 1,
    refund_status tinyint not null default 0,
    audit_remark varchar(500),
    fail_reason varchar(500),
    operator_id bigint,
    refund_no varchar(64),
    channel tinyint,
    refund_amount_cent int not null default 0,
    third_refund_no varchar(80),
    refund_payload text,
    applied_at datetime not null default current_timestamp,
    audited_at datetime,
    refunded_at datetime,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_refund_apply_refund_no (refund_no),
    index idx_refund_apply_order (order_id, id desc),
    index idx_refund_apply_status (audit_status, refund_status, applied_at desc),
    index idx_refund_apply_user (user_id, id desc)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m11-schema.sql
-- ============================================================================

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m12-course-lesson-ai-asset.sql
-- ============================================================================

create table if not exists course_lesson_ai_asset (
    id bigint primary key auto_increment,
    lesson_id bigint not null,
    transcript_status varchar(32) not null default 'PENDING',
    transcript_provider varchar(32),
    source_media_url varchar(1000),
    transcript_task_id varchar(128),
    transcript_json_url varchar(1000),
    subtitle_srt_url varchar(1000),
    subtitle_vtt_url varchar(1000),
    ai_summary mediumtext,
    summary_model varchar(64),
    transcript_generated_at datetime,
    summary_generated_at datetime,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    unique key uk_course_lesson_ai_asset_lesson (lesson_id)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m12-schema.sql
-- ============================================================================

create table if not exists course_draft (
    id bigint primary key auto_increment,
    course_id bigint not null,
    teacher_id bigint not null,
    category_id bigint not null,
    title varchar(120) not null,
    cover_url varchar(255) not null,
    course_type varchar(32) not null,
    content_form varchar(32) not null,
    price_cent int not null default 0,
    pay_type varchar(20) not null default 'FREE',
    trial_enabled tinyint not null default 0,
    status tinyint not null default 1,
    audit_remark varchar(500),
    source_version_no int not null default 1,
    target_version_no int not null default 2,
    is_hot tinyint not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_course_draft_course_status (course_id, status, updated_at desc),
    index idx_course_draft_teacher_updated (teacher_id, updated_at desc)
)
;

create table if not exists course_draft_lesson (
    id bigint primary key auto_increment,
    draft_id bigint not null,
    lesson_type varchar(20) not null,
    title varchar(120) not null,
    media_url varchar(255),
    vod_video_id varchar(64),
    content_html text,
    external_platform varchar(32),
    external_ref varchar(120),
    external_url varchar(500),
    duration_sec int not null default 0,
    sort int not null default 0,
    status tinyint not null default 1,
    is_trial tinyint not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_course_draft_lesson_draft_sort (draft_id, sort, id)
)
;

create table if not exists user_report (
    id bigint primary key auto_increment,
    reporter_user_id bigint not null,
    report_type varchar(20) not null,
    target_teacher_id bigint not null,
    target_course_id bigint,
    reason_code varchar(32) not null,
    reason_text varchar(64) not null,
    content varchar(1000) not null,
    evidence_urls text,
    status tinyint not null default 0,
    admin_remark varchar(500),
    handled_by bigint,
    handled_at datetime,
    appeal_status tinyint not null default 0,
    appeal_content varchar(1000),
    appeal_evidence_urls text,
    appeal_submitted_at datetime,
    target_teacher_name_snapshot varchar(80),
    target_course_title_snapshot varchar(120),
    reporter_nickname_snapshot varchar(80),
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_user_report_reporter_created (reporter_user_id, created_at desc),
    index idx_user_report_teacher_created (target_teacher_id, created_at desc),
    index idx_user_report_course_created (target_course_id, created_at desc),
    index idx_user_report_status_created (status, created_at desc),
    index idx_user_report_type_created (report_type, created_at desc)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m13-course-review.sql
-- ============================================================================

create table if not exists course_review (
    id bigint primary key auto_increment,
    user_id bigint not null,
    course_id bigint not null,
    order_id bigint not null,
    rating tinyint not null,
    tags varchar(200),
    content varchar(500),
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique index idx_course_review_user_course (user_id, course_id),
    index idx_course_review_course_rating (course_id, rating, created_at desc),
    index idx_course_review_course_created (course_id, created_at desc)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m14-user-checkin.sql
-- ============================================================================

create table if not exists user_checkin (
    id bigint primary key auto_increment,
    user_id bigint not null,
    checkin_date date not null,
    learn_seconds int not null default 0,
    created_at datetime not null default current_timestamp,
    unique index idx_user_checkin_user_date (user_id, checkin_date)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m15-lesson-note.sql
-- ============================================================================

create table if not exists lesson_note (
    id bigint primary key auto_increment,
    user_id bigint not null,
    course_id bigint not null,
    lesson_id bigint not null,
    timestamp_sec int not null default 0,
    content varchar(2000) not null,
    is_public tinyint not null default 1,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_lesson_note_user_lesson (user_id, lesson_id, deleted),
    index idx_lesson_note_lesson_public (lesson_id, is_public, deleted, created_at desc),
    index idx_lesson_note_user_course (user_id, course_id, deleted)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m16-user-certificate.sql
-- ============================================================================

create table if not exists user_certificate (
    id bigint primary key auto_increment,
    user_id bigint not null,
    course_id bigint not null,
    certificate_no varchar(32) not null,
    completed_at datetime not null,
    created_at datetime not null default current_timestamp,
    unique index idx_user_certificate_user_course (user_id, course_id),
    unique index idx_user_certificate_no (certificate_no)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m17-learning-plan.sql
-- ============================================================================

create table if not exists user_learning_plan (
    id bigint primary key auto_increment,
    user_id bigint not null,
    weekly_target_minutes int not null default 180,
    reminder_enabled tinyint not null default 0,
    reminder_time varchar(5) not null default '20:00',
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    unique key uk_user_learning_plan_user (user_id)
)
;

create table if not exists user_learning_queue (
    id bigint primary key auto_increment,
    user_id bigint not null,
    course_id bigint not null,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_user_learning_queue_user_course (user_id, course_id),
    index idx_user_learning_queue_user_updated (user_id, updated_at desc, id desc)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m18-learning-focus.sql
-- ============================================================================

create table if not exists user_learning_focus (
    id bigint primary key auto_increment,
    user_id bigint not null,
    course_id bigint not null,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    unique key uk_user_learning_focus_user (user_id),
    index idx_user_learning_focus_course (course_id)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m18-learning-reminder-log.sql
-- ============================================================================

create table if not exists learning_reminder_send_log (
    id bigint primary key auto_increment,
    user_id bigint not null,
    reminder_date date not null,
    reminder_time varchar(5) not null,
    status tinyint not null default 0,
    message_id bigint,
    error_msg varchar(500),
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    unique key uk_learning_reminder_user_date_time (user_id, reminder_date, reminder_time),
    index idx_learning_reminder_date_time_status (reminder_date, reminder_time, status)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m19-schema.sql
-- ============================================================================

create table if not exists live_chat_message (
    id bigint primary key auto_increment,
    room_id bigint not null,
    sender_user_id bigint not null,
    sender_nickname_snapshot varchar(64) not null,
    sender_avatar_snapshot varchar(255),
    content varchar(500) not null,
    message_type varchar(16) not null default 'TEXT',
    status tinyint not null default 1 comment '1=normal,2=deleted',
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    index idx_live_chat_room_id (room_id, id),
    index idx_live_chat_sender (sender_user_id, created_at desc)
)
;

create table if not exists live_chat_mute (
    id bigint primary key auto_increment,
    room_id bigint not null,
    user_id bigint not null,
    muted_until datetime not null,
    muted_by bigint not null,
    reason varchar(255),
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_live_chat_mute_room_user (room_id, user_id)
)
;

create table if not exists live_chat_room_notice (
    id bigint primary key auto_increment,
    room_id bigint not null,
    content varchar(500) not null,
    updated_by bigint not null,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    unique key uk_live_chat_notice_room (room_id)
)
;

-- ============================================================================
-- Schema: backend/common/src/main/resources/db/m20-ai-avatar.sql
-- ============================================================================

create table if not exists user_ai_avatar_daily_usage (
    id bigint primary key auto_increment,
    user_id bigint not null,
    usage_date date not null,
    total_count int not null default 0,
    free_count int not null default 0,
    paid_count int not null default 0,
    paid_credit int not null default 0,
    created_at datetime not null default current_timestamp,
    updated_at datetime not null default current_timestamp,
    deleted tinyint not null default 0,
    deleted_at datetime,
    unique key uk_user_ai_avatar_daily_user_date (user_id, usage_date),
    index idx_user_ai_avatar_daily_usage_date (usage_date)
)
;


