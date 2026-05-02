package com.wanyue.common.db;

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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

@Repository
public class OrderRepository {
    private final JdbcTemplate jdbcTemplate;

    public OrderRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long createOrder(String orderNo, long userId, int totalAmountCent, int payAmountCent, int orderStatus, int payStatus) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into orders(
                                order_no,
                                user_id,
                                order_status,
                                total_amount_cent,
                                pay_amount_cent,
                                pay_status,
                                created_at,
                                updated_at
                            )
                            values (?, ?, ?, ?, ?, ?, current_timestamp, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setString(1, orderNo);
            statement.setLong(2, userId);
            statement.setInt(3, orderStatus);
            statement.setInt(4, totalAmountCent);
            statement.setInt(5, payAmountCent);
            statement.setInt(6, payStatus);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create order");
        }
        return key.longValue();
    }

    public void createItems(long orderId, List<OrderItemRecord> items) {
        for (OrderItemRecord item : items) {
            jdbcTemplate.update("""
                            insert into order_item(order_id, course_id, course_title, price_cent, created_at, updated_at)
                            values (?, ?, ?, ?, current_timestamp, current_timestamp)
                            """,
                    orderId,
                    item.courseId(),
                    item.courseTitle(),
                    item.priceCent()
            );
        }
    }

    public Optional<OrderRecord> findById(long orderId) {
        List<OrderRecord> rows = jdbcTemplate.query("""
                        select id, order_no, user_id, order_status, total_amount_cent, pay_amount_cent, pay_status, created_at, updated_at
                        from orders
                        where id = ?
                        limit 1
                        """,
                this::mapOrder,
                orderId
        );
        return rows.stream().findFirst();
    }

    public Optional<OrderRecord> findByOrderNo(String orderNo) {
        List<OrderRecord> rows = jdbcTemplate.query("""
                        select id, order_no, user_id, order_status, total_amount_cent, pay_amount_cent, pay_status, created_at, updated_at
                        from orders
                        where order_no = ?
                        limit 1
                        """,
                this::mapOrder,
                orderNo
        );
        return rows.stream().findFirst();
    }

    public Optional<OrderRecord> findByOrderNoAndUserId(String orderNo, long userId) {
        List<OrderRecord> rows = jdbcTemplate.query("""
                        select id, order_no, user_id, order_status, total_amount_cent, pay_amount_cent, pay_status, created_at, updated_at
                        from orders
                        where order_no = ? and user_id = ?
                        limit 1
                        """,
                this::mapOrder,
                orderNo,
                userId
        );
        return rows.stream().findFirst();
    }

    public Optional<OrderRecord> findByOrderNoForUpdate(String orderNo) {
        List<OrderRecord> rows = jdbcTemplate.query("""
                        select id, order_no, user_id, order_status, total_amount_cent, pay_amount_cent, pay_status, created_at, updated_at
                        from orders
                        where order_no = ?
                        limit 1
                        for update
                        """,
                this::mapOrder,
                orderNo
        );
        return rows.stream().findFirst();
    }

    public Optional<OrderRecord> findByIdAndUserId(long orderId, long userId) {
        List<OrderRecord> rows = jdbcTemplate.query("""
                        select id, order_no, user_id, order_status, total_amount_cent, pay_amount_cent, pay_status, created_at, updated_at
                        from orders
                        where id = ? and user_id = ?
                        limit 1
                        """,
                this::mapOrder,
                orderId,
                userId
        );
        return rows.stream().findFirst();
    }

    public List<OrderRecord> findByUserId(long userId) {
        return jdbcTemplate.query("""
                        select id, order_no, user_id, order_status, total_amount_cent, pay_amount_cent, pay_status, created_at, updated_at
                        from orders
                        where user_id = ?
                        order by created_at desc, id desc
                        """,
                this::mapOrder,
                userId
        );
    }

    public List<OrderItemRecord> findItemsByOrderIds(List<Long> orderIds) {
        List<Long> safeIds = deduplicateIds(orderIds);
        if (safeIds.isEmpty()) {
            return List.of();
        }
        List<Object> args = new ArrayList<>(safeIds);
        return jdbcTemplate.query("""
                        select id, order_id, course_id, course_title, price_cent, created_at, updated_at
                        from order_item
                        where order_id in (%s)
                        order by order_id asc, id asc
                        """.formatted(placeholders(safeIds.size())),
                this::mapOrderItem,
                args.toArray()
        );
    }

    public int closePendingOrder(long orderId, long userId) {
        return jdbcTemplate.update("""
                        update orders
                        set order_status = 2,
                            updated_at = current_timestamp
                        where id = ? and user_id = ? and order_status = 0
                        """,
                orderId,
                userId
        );
    }

    public int markOrderPaying(long orderId) {
        return jdbcTemplate.update("""
                        update orders
                        set pay_status = 1,
                            updated_at = current_timestamp
                        where id = ? and order_status = 0 and pay_status = 0
                        """,
                orderId
        );
    }

    public int markOrderPaid(long orderId) {
        return jdbcTemplate.update("""
                        update orders
                        set order_status = 1,
                            pay_status = 2,
                            updated_at = current_timestamp
                        where id = ? and order_status in (0, 2) and pay_status in (0, 1, 3)
                        """,
                orderId
        );
    }

    public int markOrderRefunded(long orderId) {
        return jdbcTemplate.update("""
                        update orders
                        set order_status = 3,
                            pay_status = 4,
                            updated_at = current_timestamp
                        where id = ? and order_status = 1 and pay_status = 2
                        """,
                orderId
        );
    }

    public int closeExpiredPendingOrders(LocalDateTime expireBefore) {
        return jdbcTemplate.update("""
                        update orders
                        set order_status = 2,
                            updated_at = current_timestamp
                        where order_status = 0 and created_at <= ?
                        """,
                Timestamp.valueOf(expireBefore)
        );
    }

    private List<Long> deduplicateIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(new LinkedHashSet<>(ids));
    }

    private String placeholders(int size) {
        return String.join(", ", Collections.nCopies(size, "?"));
    }

    private OrderRecord mapOrder(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new OrderRecord(
                rs.getLong("id"),
                rs.getString("order_no"),
                rs.getLong("user_id"),
                rs.getInt("order_status"),
                rs.getInt("total_amount_cent"),
                rs.getInt("pay_amount_cent"),
                rs.getInt("pay_status"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }

    private OrderItemRecord mapOrderItem(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new OrderItemRecord(
                rs.getLong("id"),
                rs.getLong("order_id"),
                rs.getLong("course_id"),
                rs.getString("course_title"),
                rs.getInt("price_cent"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
