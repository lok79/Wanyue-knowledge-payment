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
public class PaymentRepository {
    private final JdbcTemplate jdbcTemplate;

    public PaymentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long createPayment(String orderNo, String payNo, int channel, int amountCent, int payStatus) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into payment_record(
                                order_no,
                                pay_no,
                                channel,
                                amount_cent,
                                pay_status,
                                created_at
                            )
                            values (?, ?, ?, ?, ?, current_timestamp)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setString(1, orderNo);
            statement.setString(2, payNo);
            statement.setInt(3, channel);
            statement.setInt(4, amountCent);
            statement.setInt(5, payStatus);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create payment");
        }
        return key.longValue();
    }

    public Optional<PaymentRecord> findLatestByOrderNo(String orderNo, int channel) {
        List<PaymentRecord> rows = jdbcTemplate.query("""
                        select id, order_no, pay_no, third_trade_no, channel, amount_cent, pay_status,
                               callback_payload, callback_at, created_at
                        from payment_record
                        where order_no = ? and channel = ?
                        order by id desc
                        limit 1
                        """,
                this::mapPayment,
                orderNo,
                channel
        );
        return rows.stream().findFirst();
    }

    public Optional<PaymentRecord> findLatestByOrderNo(String orderNo) {
        List<PaymentRecord> rows = jdbcTemplate.query("""
                        select id, order_no, pay_no, third_trade_no, channel, amount_cent, pay_status,
                               callback_payload, callback_at, created_at
                        from payment_record
                        where order_no = ?
                        order by case when pay_status = 2 then 0 else 1 end, id desc
                        limit 1
                        """,
                this::mapPayment,
                orderNo
        );
        return rows.stream().findFirst();
    }

    public Optional<PaymentRecord> findLatestByOrderNoForUpdate(String orderNo) {
        List<PaymentRecord> rows = jdbcTemplate.query("""
                        select id, order_no, pay_no, third_trade_no, channel, amount_cent, pay_status,
                               callback_payload, callback_at, created_at
                        from payment_record
                        where order_no = ?
                        order by case when pay_status = 2 then 0 else 1 end, id desc
                        limit 1
                        for update
                        """,
                this::mapPayment,
                orderNo
        );
        return rows.stream().findFirst();
    }

    public Optional<PaymentRecord> findPendingByOrderNoForUpdate(String orderNo, int channel) {
        List<PaymentRecord> rows = jdbcTemplate.query("""
                        select id, order_no, pay_no, third_trade_no, channel, amount_cent, pay_status,
                               callback_payload, callback_at, created_at
                        from payment_record
                        where order_no = ? and channel = ? and pay_status = 1
                        order by id desc
                        limit 1
                        for update
                        """,
                this::mapPayment,
                orderNo,
                channel
        );
        return rows.stream().findFirst();
    }

    public Optional<PaymentRecord> findByPayNoForUpdate(String payNo) {
        List<PaymentRecord> rows = jdbcTemplate.query("""
                        select id, order_no, pay_no, third_trade_no, channel, amount_cent, pay_status,
                               callback_payload, callback_at, created_at
                        from payment_record
                        where pay_no = ?
                        limit 1
                        for update
                        """,
                this::mapPayment,
                payNo
        );
        return rows.stream().findFirst();
    }

    public void markSuccess(long id, String thirdTradeNo, String callbackPayload) {
        jdbcTemplate.update("""
                        update payment_record
                        set third_trade_no = ?,
                            pay_status = 2,
                            callback_payload = ?,
                            callback_at = current_timestamp
                        where id = ?
                        """,
                thirdTradeNo,
                callbackPayload,
                id
        );
    }

    public void markFailed(long id, String thirdTradeNo, String callbackPayload) {
        jdbcTemplate.update("""
                        update payment_record
                        set third_trade_no = ?,
                            pay_status = 3,
                            callback_payload = ?,
                            callback_at = current_timestamp
                        where id = ?
                        """,
                thirdTradeNo,
                callbackPayload,
                id
        );
    }

    public void grantCourseAccess(long userId, long orderId, List<Long> courseIds) {
        for (Long courseId : courseIds) {
            jdbcTemplate.update("""
                            insert into course_access(
                                user_id,
                                course_id,
                                order_id,
                                access_status,
                                bought_at,
                                created_at,
                                updated_at,
                                deleted
                            )
                            values (?, ?, ?, 1, current_timestamp, current_timestamp, current_timestamp, 0)
                            on duplicate key update
                                order_id = values(order_id),
                                access_status = 1,
                                bought_at = values(bought_at),
                                updated_at = current_timestamp,
                                deleted = 0,
                                deleted_at = null
                            """,
                    userId,
                    courseId,
                    orderId
            );
        }
    }

    public void revokeCourseAccess(long userId, long refundedOrderId, List<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return;
        }
        for (Long courseId : courseIds) {
            jdbcTemplate.update("""
                            update course_access ca
                            set ca.access_status = 0,
                                ca.updated_at = current_timestamp
                            where ca.user_id = ?
                              and ca.course_id = ?
                              and ca.deleted = 0
                              and not exists (
                                  select 1
                                  from orders o
                                  join order_item oi on oi.order_id = o.id
                                  where o.user_id = ?
                                    and oi.course_id = ?
                                    and o.id <> ?
                                    and o.order_status = 1
                                    and o.pay_status = 2
                              )
                            """,
                    userId,
                    courseId,
                    userId,
                    courseId,
                    refundedOrderId
            );
        }
    }

    public int countGrantedAccess(long userId, List<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return 0;
        }
        String placeholders = String.join(", ", java.util.Collections.nCopies(courseIds.size(), "?"));
        Object[] args = new Object[courseIds.size() + 1];
        args[0] = userId;
        for (int i = 0; i < courseIds.size(); i++) {
            args[i + 1] = courseIds.get(i);
        }
        Integer count = jdbcTemplate.queryForObject("""
                        select count(1)
                        from course_access
                        where user_id = ?
                          and access_status = 1
                          and deleted = 0
                          and course_id in (%s)
                        """.formatted(placeholders),
                Integer.class,
                args
        );
        return count == null ? 0 : count;
    }

    private PaymentRecord mapPayment(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp callbackAt = rs.getTimestamp("callback_at");
        return new PaymentRecord(
                rs.getLong("id"),
                rs.getString("order_no"),
                rs.getString("pay_no"),
                rs.getString("third_trade_no"),
                rs.getInt("channel"),
                rs.getInt("amount_cent"),
                rs.getInt("pay_status"),
                rs.getString("callback_payload"),
                callbackAt == null ? null : callbackAt.toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
