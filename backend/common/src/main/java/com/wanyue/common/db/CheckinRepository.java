package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

@Repository
public class CheckinRepository {
    private final JdbcTemplate jdbcTemplate;

    public CheckinRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record CheckinRow(long id, long userId, LocalDate checkinDate, int learnSeconds) {}

    public CheckinRow findTodayCheckin(long userId) {
        List<CheckinRow> rows = jdbcTemplate.query(
                "select id, user_id, checkin_date, learn_seconds from user_checkin where user_id = ? and checkin_date = current_date()",
                this::mapCheckinRow, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long upsertTodayCheckin(long userId, int learnSeconds) {
        List<CheckinRow> existing = jdbcTemplate.query(
                "select id, user_id, checkin_date, learn_seconds from user_checkin where user_id = ? and checkin_date = current_date()",
                this::mapCheckinRow, userId);
        if (!existing.isEmpty()) {
            jdbcTemplate.update(
                    "update user_checkin set learn_seconds = learn_seconds + ? where id = ?",
                    learnSeconds, existing.get(0).id());
            return existing.get(0).id();
        }
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "insert into user_checkin (user_id, checkin_date, learn_seconds) values (?, current_date(), ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setInt(2, learnSeconds);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) throw new IllegalStateException("Failed to insert checkin record");
        return key.longValue();
    }

    public int countTotalCheckinDays(long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(distinct checkin_date) from user_checkin where user_id = ?",
                Integer.class, userId);
        return count != null ? count : 0;
    }

    public int computeStreakDays(long userId) {
        List<LocalDate> dates = jdbcTemplate.query(
                "select distinct checkin_date from user_checkin where user_id = ? order by checkin_date desc limit 400",
                (rs, i) -> rs.getDate("checkin_date").toLocalDate(),
                userId);
        if (dates.isEmpty()) return 0;

        LocalDate today = LocalDate.now();
        LocalDate expected = today;
        if (!dates.contains(today)) {
            expected = today.minusDays(1);
            if (!dates.contains(expected)) return 0;
        }

        int streak = 0;
        LocalDate cursor = expected;
        while (dates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    public List<CheckinRow> findCalendarRows(long userId, LocalDate monthStart, LocalDate monthEnd) {
        return jdbcTemplate.query(
                "select id, user_id, checkin_date, learn_seconds from user_checkin where user_id = ? and checkin_date >= ? and checkin_date <= ? order by checkin_date",
                this::mapCheckinRow, userId, monthStart, monthEnd);
    }

    public LocalDate findLastCheckinDate(long userId) {
        List<LocalDate> dates = jdbcTemplate.query(
                "select checkin_date from user_checkin where user_id = ? order by checkin_date desc limit 1",
                (rs, i) -> rs.getDate("checkin_date").toLocalDate(),
                userId);
        return dates.isEmpty() ? null : dates.get(0);
    }

    public int sumLearnSecondsBetween(long userId, LocalDate from, LocalDate to) {
        Integer total = jdbcTemplate.queryForObject(
                "select coalesce(sum(learn_seconds), 0) from user_checkin where user_id = ? and checkin_date >= ? and checkin_date <= ?",
                Integer.class,
                userId,
                from,
                to
        );
        return total == null ? 0 : total;
    }

    public int findLearnSecondsByDate(long userId, LocalDate date) {
        Integer total = jdbcTemplate.queryForObject(
                "select coalesce(sum(learn_seconds), 0) from user_checkin where user_id = ? and checkin_date = ?",
                Integer.class,
                userId,
                date
        );
        return total == null ? 0 : total;
    }

    private CheckinRow mapCheckinRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new CheckinRow(
                rs.getLong("id"), rs.getLong("user_id"),
                rs.getDate("checkin_date").toLocalDate(),
                rs.getInt("learn_seconds"));
    }
}
