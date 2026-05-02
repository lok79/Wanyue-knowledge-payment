package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
public class NoteRepository {
    private static final String NOTE_SELECT = """
            select n.id,
                   n.user_id,
                   n.course_id,
                   n.lesson_id,
                   n.timestamp_sec,
                   n.content,
                   n.is_public,
                   u.nickname,
                   u.avatar,
                   cl.title as lesson_title,
                   n.created_at,
                   n.updated_at
            from lesson_note n
            join users u on u.id = n.user_id and u.deleted = 0
            left join course_lesson cl on cl.id = n.lesson_id and cl.deleted = 0
            """;

    private final JdbcTemplate jdbcTemplate;

    public NoteRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record NoteRow(
            long id,
            long userId,
            long courseId,
            long lessonId,
            int timestampSec,
            String content,
            int isPublic,
            String nickname,
            String avatar,
            String lessonTitle,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public long insert(long userId, long courseId, long lessonId, int timestampSec, String content, boolean isPublic) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into lesson_note(
                                user_id,
                                course_id,
                                lesson_id,
                                timestamp_sec,
                                content,
                                is_public,
                                created_at,
                                updated_at,
                                deleted,
                                deleted_at
                            )
                            values (?, ?, ?, ?, ?, ?, current_timestamp, current_timestamp, 0, null)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, userId);
            statement.setLong(2, courseId);
            statement.setLong(3, lessonId);
            statement.setInt(4, timestampSec);
            statement.setString(5, content);
            statement.setInt(6, isPublic ? 1 : 0);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create note");
        }
        return key.longValue();
    }

    public void update(long noteId, long userId, String content, Boolean isPublic) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                update lesson_note
                set updated_at = current_timestamp
                """);
        if (content != null) {
            sql.append(", content = ?");
            args.add(content);
        }
        if (isPublic != null) {
            sql.append(", is_public = ?");
            args.add(isPublic ? 1 : 0);
        }
        sql.append("""
                 where id = ?
                   and user_id = ?
                   and deleted = 0
                """);
        args.add(noteId);
        args.add(userId);
        jdbcTemplate.update(sql.toString(), args.toArray());
    }

    public void softDelete(long noteId, long userId) {
        jdbcTemplate.update("""
                        update lesson_note
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ?
                          and user_id = ?
                          and deleted = 0
                        """,
                noteId,
                userId
        );
    }

    public NoteRow findById(long noteId) {
        List<NoteRow> rows = jdbcTemplate.query(NOTE_SELECT + """
                        where n.id = ?
                          and n.deleted = 0
                        limit 1
                        """,
                this::mapNoteRow,
                noteId
        );
        return rows.stream().findFirst().orElse(null);
    }

    public List<NoteRow> listByUserAndLesson(long userId, long lessonId) {
        return jdbcTemplate.query(NOTE_SELECT + """
                        where n.user_id = ?
                          and n.lesson_id = ?
                          and n.deleted = 0
                        order by n.timestamp_sec asc, n.created_at asc, n.id asc
                        """,
                this::mapNoteRow,
                userId,
                lessonId
        );
    }

    public List<NoteRow> listPublicByLesson(long lessonId, int offset, int limit) {
        return jdbcTemplate.query(NOTE_SELECT + """
                        where n.lesson_id = ?
                          and n.is_public = 1
                          and n.deleted = 0
                        order by n.created_at desc, n.id desc
                        limit ? offset ?
                        """,
                this::mapNoteRow,
                lessonId,
                limit,
                offset
        );
    }

    public long countPublicByLesson(long lessonId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from lesson_note
                        where lesson_id = ?
                          and is_public = 1
                          and deleted = 0
                        """,
                Long.class,
                lessonId
        );
        return total == null ? 0L : total;
    }

    public List<NoteRow> listByUserAndCourse(long userId, long courseId, int offset, int limit) {
        return jdbcTemplate.query(NOTE_SELECT + """
                        where n.user_id = ?
                          and n.course_id = ?
                          and n.deleted = 0
                        order by cl.sort asc, n.timestamp_sec asc, n.created_at asc, n.id asc
                        limit ? offset ?
                        """,
                this::mapNoteRow,
                userId,
                courseId,
                limit,
                offset
        );
    }

    public long countByUserAndCourse(long userId, long courseId) {
        Long total = jdbcTemplate.queryForObject("""
                        select count(1)
                        from lesson_note
                        where user_id = ?
                          and course_id = ?
                          and deleted = 0
                        """,
                Long.class,
                userId,
                courseId
        );
        return total == null ? 0L : total;
    }

    private NoteRow mapNoteRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new NoteRow(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getLong("course_id"),
                rs.getLong("lesson_id"),
                rs.getInt("timestamp_sec"),
                rs.getString("content"),
                rs.getInt("is_public"),
                rs.getString("nickname"),
                rs.getString("avatar"),
                rs.getString("lesson_title"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
