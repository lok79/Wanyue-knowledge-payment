package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public class TokenRepository {
    private final JdbcTemplate jdbcTemplate;

    public TokenRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(long userId, String accessToken, String refreshToken, LocalDateTime expireAt) {
        jdbcTemplate.update("""
                        insert into user_token(user_id, access_token, refresh_token, expire_at, created_at)
                        values (?, ?, ?, ?, current_timestamp)
                        """,
                userId, accessToken, refreshToken, expireAt);
    }

    public boolean existsActiveAccessToken(long userId, String accessToken) {
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from user_token
                        where user_id = ?
                          and access_token = ?
                          and expire_at > current_timestamp
                          and deleted = 0
                        """,
                Integer.class,
                userId,
                accessToken);
        return count != null && count > 0;
    }

    public void revokeAccessToken(long userId, String accessToken) {
        jdbcTemplate.update("""
                        update user_token
                        set deleted = 1,
                            deleted_at = current_timestamp
                        where user_id = ?
                          and access_token = ?
                          and deleted = 0
                        """,
                userId,
                accessToken);
    }
}
