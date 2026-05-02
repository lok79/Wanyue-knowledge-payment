package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class AiAvatarUsageRepository {
    private final JdbcTemplate jdbcTemplate;

    public AiAvatarUsageRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void ensureDailyRow(long userId, LocalDate usageDate) {
        jdbcTemplate.update("""
                insert into user_ai_avatar_daily_usage(
                    user_id,
                    usage_date,
                    total_count,
                    free_count,
                    paid_count,
                    paid_credit,
                    created_at,
                    updated_at,
                    deleted,
                    deleted_at
                )
                values (?, ?, 0, 0, 0, 0, current_timestamp, current_timestamp, 0, null)
                on duplicate key update
                    deleted = 0,
                    deleted_at = null,
                    updated_at = current_timestamp
                """, userId, Date.valueOf(usageDate));
    }

    public Optional<AiAvatarDailyUsageRecord> findDailyUsage(long userId, LocalDate usageDate) {
        List<AiAvatarDailyUsageRecord> rows = jdbcTemplate.query("""
                select user_id, usage_date, total_count, free_count, paid_count, paid_credit
                from user_ai_avatar_daily_usage
                where user_id = ? and usage_date = ? and deleted = 0
                limit 1
                """, this::mapRow, userId, Date.valueOf(usageDate));
        return rows.stream().findFirst();
    }

    public Optional<AiAvatarDailyUsageRecord> findDailyUsageForUpdate(long userId, LocalDate usageDate) {
        List<AiAvatarDailyUsageRecord> rows = jdbcTemplate.query("""
                select user_id, usage_date, total_count, free_count, paid_count, paid_credit
                from user_ai_avatar_daily_usage
                where user_id = ? and usage_date = ? and deleted = 0
                limit 1
                for update
                """, this::mapRow, userId, Date.valueOf(usageDate));
        return rows.stream().findFirst();
    }

    public void incrementFreeUsage(long userId, LocalDate usageDate) {
        jdbcTemplate.update("""
                update user_ai_avatar_daily_usage
                set total_count = total_count + 1,
                    free_count = free_count + 1,
                    updated_at = current_timestamp
                where user_id = ? and usage_date = ? and deleted = 0
                """, userId, Date.valueOf(usageDate));
    }

    public void incrementPaidUsage(long userId, LocalDate usageDate, int chargedCredit) {
        jdbcTemplate.update("""
                update user_ai_avatar_daily_usage
                set total_count = total_count + 1,
                    paid_count = paid_count + 1,
                    paid_credit = paid_credit + ?,
                    updated_at = current_timestamp
                where user_id = ? and usage_date = ? and deleted = 0
                """, chargedCredit, userId, Date.valueOf(usageDate));
    }

    private AiAvatarDailyUsageRecord mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new AiAvatarDailyUsageRecord(
                rs.getLong("user_id"),
                rs.getDate("usage_date").toLocalDate(),
                rs.getInt("total_count"),
                rs.getInt("free_count"),
                rs.getInt("paid_count"),
                rs.getInt("paid_credit")
        );
    }
}
