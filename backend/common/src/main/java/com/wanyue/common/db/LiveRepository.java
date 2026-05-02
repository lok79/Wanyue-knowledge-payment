package com.wanyue.common.db;

import com.wanyue.common.dto.LiveDtos;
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
public class LiveRepository {
    private static final String LIVE_ROOM_SELECT = """
            select lr.id,
                   lr.course_id,
                   lr.teacher_id,
                   lr.title,
                   lr.cover_url,
                   lr.summary,
                   lr.access_type,
                   lr.square_visible,
                   lr.start_time,
                   lr.end_time,
                   lr.actual_start_time,
                   lr.actual_end_time,
                   lr.live_status,
                   lr.push_url,
                   lr.play_url,
                   lr.replay_url,
                   lr.created_at,
                   lr.updated_at,
                   c.title as course_title,
                   u.nickname as teacher_name,
                   u.avatar as teacher_avatar,
                   (
                       select count(1)
                       from live_reservation r
                       where r.room_id = lr.id and r.deleted = 0
                   ) as reservation_count
            from live_room lr
            left join course c on c.id = lr.course_id and c.deleted = 0
            left join users u on u.id = lr.teacher_id and u.deleted = 0
            """;

    private final JdbcTemplate jdbcTemplate;

    public LiveRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<LiveRoomRecord> findRoomById(long id) {
        List<LiveRoomRecord> rows = jdbcTemplate.query(LIVE_ROOM_SELECT + """
                        where lr.id = ? and lr.deleted = 0
                        limit 1
                        """,
                this::mapRoom,
                id
        );
        return rows.stream().findFirst();
    }

    public Optional<LiveRoomRecord> findEntryRoomByCourseId(long courseId) {
        List<LiveRoomRecord> rows = jdbcTemplate.query(LIVE_ROOM_SELECT + """
                        where lr.course_id = ?
                          and lr.deleted = 0
                        order by case
                                   when lr.live_status = 1 then 0
                                   when lr.live_status = 0 then 1
                                   else 2
                                 end asc,
                                 case when lr.live_status = 0 then lr.start_time end asc,
                                 case when lr.live_status = 1 then coalesce(lr.actual_start_time, lr.updated_at) end desc,
                                 case when lr.live_status = 2 then coalesce(lr.actual_end_time, lr.updated_at) end desc,
                                 lr.updated_at desc,
                                 lr.id desc
                        limit 1
                        """,
                this::mapRoom,
                courseId
        );
        return rows.stream().findFirst();
    }

    public List<LiveRoomRecord> findRooms(Integer liveStatus, String accessType, Long teacherId, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(LIVE_ROOM_SELECT)
                .append(" where lr.deleted = 0 ");
        appendRoomFilters(sql, args, liveStatus, accessType, teacherId);
        sql.append(" order by lr.created_at desc, lr.id desc limit ? offset ? ");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapRoom, args.toArray());
    }

    public long countRooms(Integer liveStatus, String accessType, Long teacherId) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("select count(1) from live_room lr where lr.deleted = 0 ");
        appendRoomFilters(sql, args, liveStatus, accessType, teacherId);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<LiveRoomRecord> findSquareRooms(Long viewerUserId, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(LIVE_ROOM_SELECT)
                .append(" where lr.deleted = 0 and lr.square_visible = 1 ");
        if (viewerUserId == null) {
            sql.append(" and lr.access_type = ? ");
            args.add(LiveDtos.ACCESS_TYPE_PUBLIC);
        } else {
            sql.append("""
                     and (
                         lr.access_type = ?
                         or (
                             lr.access_type = ?
                             and exists (
                                 select 1
                                 from course_access ca
                                 join course c2 on c2.id = ca.course_id and c2.teacher_id = lr.teacher_id and c2.deleted = 0
                                 join users u2 on u2.id = ca.user_id and u2.deleted = 0 and u2.status = 1
                                 where ca.user_id = ?
                                   and ca.access_status = 1
                                   and ca.deleted = 0
                             )
                         )
                     )
                    """);
            args.add(LiveDtos.ACCESS_TYPE_PUBLIC);
            args.add(LiveDtos.ACCESS_TYPE_TEACHER_MEMBER);
            args.add(viewerUserId);
        }
        sql.append("""
                 order by case
                            when lr.live_status = 1 then 0
                            when lr.live_status = 0 then 1
                            else 2
                          end asc,
                          case when lr.live_status = 0 then lr.start_time end asc,
                          case when lr.live_status = 1 then coalesce(lr.actual_start_time, lr.updated_at) end desc,
                          lr.updated_at desc,
                          lr.id desc
                 limit ? offset ?
                """);
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.query(sql.toString(), this::mapRoom, args.toArray());
    }

    public long countSquareRooms(Long viewerUserId) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                select count(1)
                from live_room lr
                where lr.deleted = 0
                  and lr.square_visible = 1
                """);
        if (viewerUserId == null) {
            sql.append(" and lr.access_type = ? ");
            args.add(LiveDtos.ACCESS_TYPE_PUBLIC);
        } else {
            sql.append("""
                     and (
                         lr.access_type = ?
                         or (
                             lr.access_type = ?
                             and exists (
                                 select 1
                                 from course_access ca
                                 join course c2 on c2.id = ca.course_id and c2.teacher_id = lr.teacher_id and c2.deleted = 0
                                 join users u2 on u2.id = ca.user_id and u2.deleted = 0 and u2.status = 1
                                 where ca.user_id = ?
                                   and ca.access_status = 1
                                   and ca.deleted = 0
                             )
                         )
                     )
                    """);
            args.add(LiveDtos.ACCESS_TYPE_PUBLIC);
            args.add(LiveDtos.ACCESS_TYPE_TEACHER_MEMBER);
            args.add(viewerUserId);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<LiveRoomRecord> findVisibleRoomsByTeacher(long teacherId, Long viewerUserId, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(LIVE_ROOM_SELECT)
                .append(" where lr.deleted = 0 and lr.square_visible = 1 and lr.teacher_id = ? ");
        args.add(teacherId);
        appendTeacherVisibility(sql, args, viewerUserId);
        sql.append("""
                 order by case
                            when lr.live_status = 1 then 0
                            when lr.live_status = 0 then 1
                            else 2
                          end asc,
                          case when lr.live_status = 0 then lr.start_time end asc,
                          case when lr.live_status = 1 then coalesce(lr.actual_start_time, lr.updated_at) end desc,
                          case when lr.live_status = 2 then coalesce(lr.actual_end_time, lr.updated_at) end desc,
                          lr.updated_at desc,
                          lr.id desc
                 limit ?
                """);
        args.add(limit);
        return jdbcTemplate.query(sql.toString(), this::mapRoom, args.toArray());
    }

    public long countVisibleRoomsByTeacher(long teacherId, Long viewerUserId) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                select count(1)
                from live_room lr
                where lr.deleted = 0
                  and lr.square_visible = 1
                  and lr.teacher_id = ?
                """);
        args.add(teacherId);
        appendTeacherVisibility(sql, args, viewerUserId);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public long createRoom(
            Long courseId,
            long teacherId,
            String title,
            String coverUrl,
            String summary,
            String accessType,
            boolean squareVisible,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into live_room(
                                course_id,
                                teacher_id,
                                title,
                                cover_url,
                                summary,
                                access_type,
                                square_visible,
                                start_time,
                                end_time,
                                live_status,
                                created_at,
                                updated_at
                            )
                            values (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, current_timestamp, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            if (courseId == null) {
                statement.setObject(1, null);
            } else {
                statement.setLong(1, courseId);
            }
            statement.setLong(2, teacherId);
            statement.setString(3, title);
            statement.setString(4, coverUrl);
            statement.setString(5, summary);
            statement.setString(6, accessType);
            statement.setInt(7, squareVisible ? 1 : 0);
            statement.setTimestamp(8, Timestamp.valueOf(startTime));
            statement.setTimestamp(9, endTime == null ? null : Timestamp.valueOf(endTime));
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create live room");
        }
        return key.longValue();
    }

    public void updateRoomStatus(long id, int liveStatus, LocalDateTime actualStartTime, LocalDateTime actualEndTime) {
        jdbcTemplate.update("""
                        update live_room
                        set live_status = ?,
                            actual_start_time = coalesce(?, actual_start_time),
                            actual_end_time = coalesce(?, actual_end_time),
                            end_time = case when ? is null then end_time else ? end,
                            updated_at = current_timestamp
                        where id = ? and deleted = 0
                        """,
                liveStatus,
                actualStartTime == null ? null : Timestamp.valueOf(actualStartTime),
                actualEndTime == null ? null : Timestamp.valueOf(actualEndTime),
                actualEndTime == null ? null : Timestamp.valueOf(actualEndTime),
                actualEndTime == null ? null : Timestamp.valueOf(actualEndTime),
                id
        );
    }

    public void cancelRoom(long id) {
        jdbcTemplate.update("""
                        update live_room
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ? and deleted = 0
                        """,
                id
        );
    }

    public void updateRoom(
            long id,
            String title,
            String coverUrl,
            String summary,
            String accessType,
            boolean squareVisible,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        jdbcTemplate.update("""
                        update live_room
                        set title = ?,
                            cover_url = ?,
                            summary = ?,
                            access_type = ?,
                            square_visible = ?,
                            start_time = ?,
                            end_time = ?,
                            updated_at = current_timestamp
                        where id = ? and deleted = 0
                        """,
                title,
                coverUrl,
                summary,
                accessType,
                squareVisible ? 1 : 0,
                Timestamp.valueOf(startTime),
                endTime == null ? null : Timestamp.valueOf(endTime),
                id
        );
    }

    public boolean existsOtherLivingRoom(long teacherId, long excludeRoomId) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from live_room
                        where teacher_id = ?
                          and id <> ?
                          and live_status = 1
                          and deleted = 0
                        """,
                Integer.class,
                teacherId,
                excludeRoomId
        );
        return count != null && count > 0;
    }

    public List<LiveRoomRecord> findTeacherOverlappingRooms(long teacherId, long excludeRoomId, LocalDateTime startTime, LocalDateTime endTime) {
        LocalDateTime safeEndTime = endTime == null ? startTime.plusHours(2) : endTime;
        return jdbcTemplate.query(LIVE_ROOM_SELECT + """
                        where lr.teacher_id = ?
                          and lr.id <> ?
                          and lr.deleted = 0
                          and lr.live_status <> 2
                          and lr.start_time < ?
                          and coalesce(lr.end_time, date_add(lr.start_time, interval 2 hour)) > ?
                        order by lr.start_time asc, lr.id asc
                        """,
                this::mapRoom,
                teacherId,
                excludeRoomId,
                Timestamp.valueOf(safeEndTime),
                Timestamp.valueOf(startTime)
        );
    }

    public boolean isTeacherMember(long userId, long teacherId) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from course_access ca
                        join course c on c.id = ca.course_id and c.teacher_id = ? and c.deleted = 0
                        join users u on u.id = ca.user_id and u.deleted = 0 and u.status = 1
                        where ca.user_id = ?
                          and ca.access_status = 1
                          and ca.deleted = 0
                        """,
                Integer.class,
                teacherId,
                userId
        );
        return count != null && count > 0;
    }

    public boolean isFollowingTeacher(long userId, long teacherId) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_follow
                        where user_id = ? and target_user_id = ? and deleted = 0
                        """,
                Integer.class,
                userId,
                teacherId
        );
        return count != null && count > 0;
    }

    public boolean isRoomReserved(long roomId, long userId) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from live_reservation
                        where room_id = ? and user_id = ? and deleted = 0
                        """,
                Integer.class,
                roomId,
                userId
        );
        return count != null && count > 0;
    }

    public void createReservation(long roomId, long userId) {
        jdbcTemplate.update("""
                        insert into live_reservation(room_id, user_id, created_at, updated_at, deleted, deleted_at)
                        values (?, ?, current_timestamp, current_timestamp, 0, null)
                        on duplicate key update
                            deleted = 0,
                            deleted_at = null,
                            updated_at = current_timestamp
                        """,
                roomId,
                userId
        );
    }

    public List<Long> findPushTargetUserIds(long teacherId, String accessType) {
        if (LiveDtos.ACCESS_TYPE_TEACHER_MEMBER.equals(accessType)) {
            return jdbcTemplate.query("""
                            select distinct ca.user_id
                            from course_access ca
                            join course c on c.id = ca.course_id and c.teacher_id = ? and c.deleted = 0
                            join users u on u.id = ca.user_id and u.deleted = 0 and u.status = 1
                            where ca.access_status = 1 and ca.deleted = 0
                            """,
                    (rs, rowNum) -> rs.getLong("user_id"),
                    teacherId
            );
        }
        return jdbcTemplate.query("""
                        select distinct target.user_id
                        from (
                            select uf.user_id
                            from user_follow uf
                            join users u1 on u1.id = uf.user_id and u1.deleted = 0 and u1.status = 1
                            where uf.target_user_id = ? and uf.deleted = 0
                            union
                            select ca.user_id
                            from course_access ca
                            join course c on c.id = ca.course_id and c.teacher_id = ? and c.deleted = 0
                            join users u2 on u2.id = ca.user_id and u2.deleted = 0 and u2.status = 1
                            where ca.access_status = 1 and ca.deleted = 0
                        ) target
                        """,
                (rs, rowNum) -> rs.getLong("user_id"),
                teacherId,
                teacherId
        );
    }

    public List<LiveMockChatRecord> findMockChats(long roomId) {
        return jdbcTemplate.query("""
                        select id, room_id, nickname, content, sort
                        from live_mock_chat
                        where room_id = ? and deleted = 0
                        order by sort asc, id asc
                        """,
                (rs, rowNum) -> new LiveMockChatRecord(
                        rs.getLong("id"),
                        rs.getLong("room_id"),
                        rs.getString("nickname"),
                        rs.getString("content"),
                        rs.getInt("sort")
                ),
                roomId
        );
    }

    public Optional<LiveMockReplayRecord> findMockReplay(long roomId) {
        List<LiveMockReplayRecord> rows = jdbcTemplate.query("""
                        select id, room_id, replay_title, cover_url, jump_url
                        from live_mock_replay
                        where room_id = ? and deleted = 0
                        limit 1
                        """,
                (rs, rowNum) -> new LiveMockReplayRecord(
                        rs.getLong("id"),
                        rs.getLong("room_id"),
                        rs.getString("replay_title"),
                        rs.getString("cover_url"),
                        rs.getString("jump_url")
                ),
                roomId
        );
        return rows.stream().findFirst();
    }

    public void createMockChat(long roomId, String nickname, String content, int sort) {
        jdbcTemplate.update("""
                        insert into live_mock_chat(room_id, nickname, content, sort, created_at, updated_at)
                        values (?, ?, ?, ?, current_timestamp, current_timestamp)
                        """,
                roomId,
                nickname,
                content,
                sort
        );
    }

    public void createMockReplay(long roomId, String replayTitle, String coverUrl, String jumpUrl) {
        jdbcTemplate.update("""
                        insert into live_mock_replay(room_id, replay_title, cover_url, jump_url, created_at, updated_at)
                        values (?, ?, ?, ?, current_timestamp, current_timestamp)
                        on duplicate key update
                            replay_title = values(replay_title),
                            cover_url = values(cover_url),
                            jump_url = values(jump_url),
                            updated_at = current_timestamp
                        """,
                roomId,
                replayTitle,
                coverUrl,
                jumpUrl
        );
    }

    private void appendRoomFilters(StringBuilder sql, List<Object> args, Integer liveStatus, String accessType, Long teacherId) {
        if (liveStatus != null) {
            sql.append(" and lr.live_status = ? ");
            args.add(liveStatus);
        }
        if (accessType != null && !accessType.isBlank()) {
            sql.append(" and lr.access_type = ? ");
            args.add(accessType.trim());
        }
        if (teacherId != null) {
            sql.append(" and lr.teacher_id = ? ");
            args.add(teacherId);
        }
    }

    private void appendTeacherVisibility(StringBuilder sql, List<Object> args, Long viewerUserId) {
        if (viewerUserId == null) {
            sql.append(" and lr.access_type = ? ");
            args.add(LiveDtos.ACCESS_TYPE_PUBLIC);
            return;
        }
        sql.append("""
                 and (
                     lr.access_type = ?
                     or (
                         lr.access_type = ?
                         and exists (
                             select 1
                             from course_access ca
                             join course c2 on c2.id = ca.course_id and c2.teacher_id = lr.teacher_id and c2.deleted = 0
                             join users u2 on u2.id = ca.user_id and u2.deleted = 0 and u2.status = 1
                             where ca.user_id = ?
                               and ca.access_status = 1
                               and ca.deleted = 0
                         )
                     )
                 )
                """);
        args.add(LiveDtos.ACCESS_TYPE_PUBLIC);
        args.add(LiveDtos.ACCESS_TYPE_TEACHER_MEMBER);
        args.add(viewerUserId);
    }

    private LiveRoomRecord mapRoom(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp endTime = rs.getTimestamp("end_time");
        Timestamp actualStartTime = rs.getTimestamp("actual_start_time");
        Timestamp actualEndTime = rs.getTimestamp("actual_end_time");
        Object courseId = rs.getObject("course_id");
        return new LiveRoomRecord(
                rs.getLong("id"),
                courseId == null ? null : ((Number) courseId).longValue(),
                rs.getLong("teacher_id"),
                rs.getString("title"),
                rs.getString("cover_url"),
                rs.getString("summary"),
                rs.getString("access_type"),
                rs.getInt("square_visible") == 1,
                rs.getTimestamp("start_time").toLocalDateTime(),
                endTime == null ? null : endTime.toLocalDateTime(),
                actualStartTime == null ? null : actualStartTime.toLocalDateTime(),
                actualEndTime == null ? null : actualEndTime.toLocalDateTime(),
                rs.getInt("live_status"),
                rs.getString("push_url"),
                rs.getString("play_url"),
                rs.getString("replay_url"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime(),
                rs.getLong("reservation_count"),
                rs.getString("course_title"),
                rs.getString("teacher_name"),
                rs.getString("teacher_avatar")
        );
    }
}
