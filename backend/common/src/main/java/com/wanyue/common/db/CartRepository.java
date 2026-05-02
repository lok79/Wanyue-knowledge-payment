package com.wanyue.common.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

@Repository
public class CartRepository {
    private static final String CART_SELECT = """
            select ci.id,
                   ci.user_id,
                   ci.course_id,
                   coalesce(c.title, '课程已失效') as course_title,
                   c.cover_url,
                   u.nickname as teacher_name,
                   coalesce(c.price_cent, 0) as price_cent,
                   coalesce(c.status, -1) as course_status,
                   ci.selected,
                   ci.created_at,
                   ci.updated_at
            from cart_item ci
            left join course c on c.id = ci.course_id and c.deleted = 0
            left join users u on u.id = c.teacher_id and u.deleted = 0
            """;

    private final JdbcTemplate jdbcTemplate;

    public CartRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void saveOrSelect(long userId, long courseId) {
        jdbcTemplate.update("""
                        insert into cart_item(user_id, course_id, selected, created_at, updated_at)
                        values (?, ?, 1, current_timestamp, current_timestamp)
                        on duplicate key update
                            selected = values(selected),
                            deleted = 0,
                            deleted_at = null,
                            updated_at = current_timestamp
                        """,
                userId,
                courseId
        );
    }

    public List<CartItemRecord> findByUserId(long userId) {
        return jdbcTemplate.query(CART_SELECT + """
                        where ci.user_id = ? and ci.deleted = 0
                        order by ci.updated_at desc, ci.id desc
                        """,
                this::mapCartItem,
                userId
        );
    }

    public Optional<CartItemRecord> findById(long userId, long itemId) {
        List<CartItemRecord> rows = jdbcTemplate.query(CART_SELECT + """
                        where ci.user_id = ? and ci.id = ? and ci.deleted = 0
                        limit 1
                        """,
                this::mapCartItem,
                userId,
                itemId
        );
        return rows.stream().findFirst();
    }

    public Optional<CartItemRecord> findByUserAndCourseId(long userId, long courseId) {
        List<CartItemRecord> rows = jdbcTemplate.query(CART_SELECT + """
                        where ci.user_id = ? and ci.course_id = ? and ci.deleted = 0
                        limit 1
                        """,
                this::mapCartItem,
                userId,
                courseId
        );
        return rows.stream().findFirst();
    }

    public List<CartItemRecord> findByIds(long userId, List<Long> itemIds) {
        List<Long> safeIds = deduplicateIds(itemIds);
        if (safeIds.isEmpty()) {
            return List.of();
        }
        List<Object> args = new ArrayList<>();
        args.add(userId);
        args.addAll(safeIds);
        return jdbcTemplate.query(CART_SELECT + """
                        where ci.user_id = ? and ci.deleted = 0 and ci.id in (%s)
                        order by ci.updated_at desc, ci.id desc
                        """.formatted(placeholders(safeIds.size())),
                this::mapCartItem,
                args.toArray()
        );
    }

    public void updateSelected(long userId, long itemId, boolean selected) {
        jdbcTemplate.update("""
                        update cart_item
                        set selected = ?,
                            updated_at = current_timestamp
                        where user_id = ? and id = ? and deleted = 0
                        """,
                selected,
                userId,
                itemId
        );
    }

    public void deleteById(long userId, long itemId) {
        jdbcTemplate.update("""
                        update cart_item
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where user_id = ? and id = ? and deleted = 0
                        """,
                userId,
                itemId
        );
    }

    public void deleteByIds(long userId, List<Long> itemIds) {
        List<Long> safeIds = deduplicateIds(itemIds);
        if (safeIds.isEmpty()) {
            return;
        }
        List<Object> args = new ArrayList<>();
        args.add(userId);
        args.addAll(safeIds);
        jdbcTemplate.update("""
                        update cart_item
                        set deleted = 1,
                            deleted_at = current_timestamp,
                            updated_at = current_timestamp
                        where user_id = ? and deleted = 0 and id in (%s)
                        """.formatted(placeholders(safeIds.size())),
                args.toArray()
        );
    }

    private List<Long> deduplicateIds(List<Long> itemIds) {
        if (itemIds == null || itemIds.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(new LinkedHashSet<>(itemIds));
    }

    private String placeholders(int size) {
        return String.join(", ", java.util.Collections.nCopies(size, "?"));
    }

    private CartItemRecord mapCartItem(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new CartItemRecord(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getLong("course_id"),
                rs.getString("course_title"),
                rs.getString("cover_url"),
                rs.getString("teacher_name"),
                rs.getInt("price_cent"),
                rs.getInt("course_status"),
                rs.getBoolean("selected"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
