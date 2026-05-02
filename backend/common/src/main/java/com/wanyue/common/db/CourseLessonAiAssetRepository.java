package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class CourseLessonAiAssetRepository {
    private static final String SELECT_SQL = """
            select id,
                   lesson_id,
                   transcript_status,
                   transcript_provider,
                   source_media_url,
                   transcript_task_id,
                   transcript_json_url,
                   subtitle_srt_url,
                   subtitle_vtt_url,
                   ai_summary,
                   summary_model,
                   transcript_generated_at,
                   summary_generated_at,
                   created_at,
                   updated_at
            from course_lesson_ai_asset
            """;

    private final JdbcTemplate jdbcTemplate;

    public CourseLessonAiAssetRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<CourseLessonAiAssetRecord> findByLessonId(long lessonId) {
        List<CourseLessonAiAssetRecord> rows = jdbcTemplate.query(SELECT_SQL + """
                        where lesson_id = ?
                        limit 1
                        """,
                this::mapRow,
                lessonId
        );
        return rows.stream().findFirst();
    }

    public long saveOrUpdate(
            long lessonId,
            String transcriptStatus,
            String transcriptProvider,
            String sourceMediaUrl,
            String transcriptTaskId,
            String transcriptJsonUrl,
            String subtitleSrtUrl,
            String subtitleVttUrl,
            String aiSummary,
            String summaryModel,
            LocalDateTime transcriptGeneratedAt,
            LocalDateTime summaryGeneratedAt
    ) {
        Optional<Long> existingId = jdbcTemplate.query("""
                        select id
                        from course_lesson_ai_asset
                        where lesson_id = ?
                        limit 1
                        """,
                (rs, rowNum) -> rs.getLong("id"),
                lessonId
        ).stream().findFirst();
        if (existingId.isPresent()) {
            jdbcTemplate.update("""
                            update course_lesson_ai_asset
                            set transcript_status = ?,
                                transcript_provider = ?,
                                source_media_url = ?,
                                transcript_task_id = ?,
                                transcript_json_url = ?,
                                subtitle_srt_url = ?,
                                subtitle_vtt_url = ?,
                                ai_summary = ?,
                                summary_model = ?,
                                transcript_generated_at = ?,
                                summary_generated_at = ?,
                                updated_at = current_timestamp
                            where id = ?
                            """,
                    transcriptStatus,
                    transcriptProvider,
                    sourceMediaUrl,
                    transcriptTaskId,
                    transcriptJsonUrl,
                    subtitleSrtUrl,
                    subtitleVttUrl,
                    aiSummary,
                    summaryModel,
                    toTimestamp(transcriptGeneratedAt),
                    toTimestamp(summaryGeneratedAt),
                    existingId.get()
            );
            return existingId.get();
        }

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into course_lesson_ai_asset(
                                lesson_id,
                                transcript_status,
                                transcript_provider,
                                source_media_url,
                                transcript_task_id,
                                transcript_json_url,
                                subtitle_srt_url,
                                subtitle_vtt_url,
                                ai_summary,
                                summary_model,
                                transcript_generated_at,
                                summary_generated_at,
                                created_at,
                                updated_at
                            ) values (?,?,?,?,?,?,?,?,?,?,?,?,current_timestamp,current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, lessonId);
            statement.setString(2, transcriptStatus);
            statement.setString(3, transcriptProvider);
            statement.setString(4, sourceMediaUrl);
            statement.setString(5, transcriptTaskId);
            statement.setString(6, transcriptJsonUrl);
            statement.setString(7, subtitleSrtUrl);
            statement.setString(8, subtitleVttUrl);
            statement.setString(9, aiSummary);
            statement.setString(10, summaryModel);
            statement.setTimestamp(11, toTimestamp(transcriptGeneratedAt));
            statement.setTimestamp(12, toTimestamp(summaryGeneratedAt));
            return statement;
        }, keyHolder);
        return keyHolder.getKey() == null ? 0L : keyHolder.getKey().longValue();
    }

    private CourseLessonAiAssetRecord mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new CourseLessonAiAssetRecord(
                rs.getLong("id"),
                rs.getLong("lesson_id"),
                rs.getString("transcript_status"),
                rs.getString("transcript_provider"),
                rs.getString("source_media_url"),
                rs.getString("transcript_task_id"),
                rs.getString("transcript_json_url"),
                rs.getString("subtitle_srt_url"),
                rs.getString("subtitle_vtt_url"),
                rs.getString("ai_summary"),
                rs.getString("summary_model"),
                toLocalDateTime(rs.getTimestamp("transcript_generated_at")),
                toLocalDateTime(rs.getTimestamp("summary_generated_at")),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private Timestamp toTimestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    private LocalDateTime toLocalDateTime(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }
}
