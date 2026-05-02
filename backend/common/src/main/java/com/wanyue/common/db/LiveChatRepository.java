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
public class LiveChatRepository {
    private final JdbcTemplate jdbcTemplate;

    public LiveChatRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<LiveChatMessageRecord> findMessages(long roomId, long beforeId, int limit) {
        String beforeFilter = beforeId > 0 ? " and id < ? " : "";
        String sql = """
                select id,
                       room_id,
                       sender_user_id,
                       sender_nickname_snapshot,
                       sender_avatar_snapshot,
                       content,
                       message_type,
                       status,
                       created_at,
                       updated_at
                from live_chat_message
                where room_id = ?
                  and deleted = 0
                  and status = 1
                """ + beforeFilter + """
                order by id desc
                limit ?
                """;
        if (beforeId > 0) {
            return jdbcTemplate.query(sql, this::mapMessage, roomId, beforeId, limit);
        }
        return jdbcTemplate.query(sql, this::mapMessage, roomId, limit);
    }

    public Optional<LiveChatMessageRecord> findMessageById(long messageId) {
        List<LiveChatMessageRecord> rows = jdbcTemplate.query("""
                        select id,
                               room_id,
                               sender_user_id,
                               sender_nickname_snapshot,
                               sender_avatar_snapshot,
                               content,
                               message_type,
                               status,
                               created_at,
                               updated_at
                        from live_chat_message
                        where id = ?
                          and deleted = 0
                        limit 1
                        """,
                this::mapMessage,
                messageId
        );
        return rows.stream().findFirst();
    }

    public long createMessage(
            long roomId,
            long senderUserId,
            String senderNicknameSnapshot,
            String senderAvatarSnapshot,
            String content,
            String messageType
    ) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into live_chat_message(
                                room_id,
                                sender_user_id,
                                sender_nickname_snapshot,
                                sender_avatar_snapshot,
                                content,
                                message_type,
                                status,
                                created_at,
                                updated_at,
                                deleted,
                                deleted_at
                            )
                            values (?, ?, ?, ?, ?, ?, 1, current_timestamp, current_timestamp, 0, null)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, roomId);
            statement.setLong(2, senderUserId);
            statement.setString(3, senderNicknameSnapshot);
            statement.setString(4, senderAvatarSnapshot);
            statement.setString(5, content);
            statement.setString(6, messageType);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create live chat message");
        }
        return key.longValue();
    }

    public int softDeleteMessage(long roomId, long messageId) {
        return jdbcTemplate.update("""
                        update live_chat_message
                        set status = 2,
                            deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ?
                          and room_id = ?
                          and deleted = 0
                          and status = 1
                        """,
                messageId,
                roomId
        );
    }

    public Optional<LiveChatMuteRecord> findActiveMute(long roomId, long userId, LocalDateTime now) {
        List<LiveChatMuteRecord> rows = jdbcTemplate.query("""
                        select id,
                               room_id,
                               user_id,
                               muted_until,
                               muted_by,
                               reason,
                               created_at,
                               updated_at
                        from live_chat_mute
                        where room_id = ?
                          and user_id = ?
                          and deleted = 0
                          and muted_until > ?
                        limit 1
                        """,
                this::mapMute,
                roomId,
                userId,
                Timestamp.valueOf(now)
        );
        return rows.stream().findFirst();
    }

    public List<LiveChatMuteRecord> findActiveMutes(long roomId, LocalDateTime now) {
        return jdbcTemplate.query("""
                        select id,
                               room_id,
                               user_id,
                               muted_until,
                               muted_by,
                               reason,
                               created_at,
                               updated_at
                        from live_chat_mute
                        where room_id = ?
                          and deleted = 0
                          and muted_until > ?
                        order by muted_until desc, id desc
                        """,
                this::mapMute,
                roomId,
                Timestamp.valueOf(now)
        );
    }

    public void upsertMute(long roomId, long userId, LocalDateTime mutedUntil, long mutedBy, String reason) {
        jdbcTemplate.update("""
                        insert into live_chat_mute(
                            room_id,
                            user_id,
                            muted_until,
                            muted_by,
                            reason,
                            created_at,
                            updated_at,
                            deleted,
                            deleted_at
                        )
                        values (?, ?, ?, ?, ?, current_timestamp, current_timestamp, 0, null)
                        on duplicate key update
                            muted_until = values(muted_until),
                            muted_by = values(muted_by),
                            reason = values(reason),
                            deleted = 0,
                            deleted_at = null,
                            updated_at = current_timestamp
                        """,
                roomId,
                userId,
                Timestamp.valueOf(mutedUntil),
                mutedBy,
                reason
        );
    }

    public int unmute(long roomId, long userId) {
        return jdbcTemplate.update("""
                        update live_chat_mute
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where room_id = ?
                          and user_id = ?
                          and deleted = 0
                        """,
                roomId,
                userId
        );
    }

    public Optional<LiveChatRoomNoticeRecord> findRoomNotice(long roomId) {
        List<LiveChatRoomNoticeRecord> rows = jdbcTemplate.query("""
                        select id,
                               room_id,
                               content,
                               updated_by,
                               created_at,
                               updated_at
                        from live_chat_room_notice
                        where room_id = ?
                        limit 1
                        """,
                this::mapNotice,
                roomId
        );
        return rows.stream().findFirst();
    }

    public void upsertRoomNotice(long roomId, String content, long updatedBy) {
        jdbcTemplate.update("""
                        insert into live_chat_room_notice(
                            room_id,
                            content,
                            updated_by,
                            created_at,
                            updated_at
                        )
                        values (?, ?, ?, current_timestamp, current_timestamp)
                        on duplicate key update
                            content = values(content),
                            updated_by = values(updated_by),
                            updated_at = current_timestamp
                        """,
                roomId,
                content,
                updatedBy
        );
    }

    private LiveChatMessageRecord mapMessage(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new LiveChatMessageRecord(
                rs.getLong("id"),
                rs.getLong("room_id"),
                rs.getLong("sender_user_id"),
                rs.getString("sender_nickname_snapshot"),
                rs.getString("sender_avatar_snapshot"),
                rs.getString("content"),
                rs.getString("message_type"),
                rs.getInt("status"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private LiveChatMuteRecord mapMute(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new LiveChatMuteRecord(
                rs.getLong("id"),
                rs.getLong("room_id"),
                rs.getLong("user_id"),
                rs.getTimestamp("muted_until").toLocalDateTime(),
                rs.getLong("muted_by"),
                rs.getString("reason"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private LiveChatRoomNoticeRecord mapNotice(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new LiveChatRoomNoticeRecord(
                rs.getLong("id"),
                rs.getLong("room_id"),
                rs.getString("content"),
                rs.getLong("updated_by"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
