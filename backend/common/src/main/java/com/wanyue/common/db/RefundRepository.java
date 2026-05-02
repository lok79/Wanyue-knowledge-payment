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
public class RefundRepository {
    private final JdbcTemplate jdbcTemplate;

    public RefundRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long createApply(long orderId, String orderNo, long userId, String reasonCode, int refundAmountCent) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                            insert into refund_apply(
                                order_id,
                                order_no,
                                user_id,
                                reason_code,
                                refund_amount_cent,
                                applied_at,
                                created_at,
                                updated_at,
                                deleted,
                                deleted_at
                            )
                            values (?, ?, ?, ?, ?, current_timestamp, current_timestamp, current_timestamp, 0, null)
                            """,
                    Statement.RETURN_GENERATED_KEYS
            );
            statement.setLong(1, orderId);
            statement.setString(2, orderNo);
            statement.setLong(3, userId);
            statement.setString(4, reasonCode);
            statement.setInt(5, refundAmountCent);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to create refund apply");
        }
        return key.longValue();
    }

    public Optional<RefundApplyRecord> findById(long id) {
        List<RefundApplyRecord> rows = jdbcTemplate.query("""
                        select id, order_id, order_no, user_id, reason_code, audit_status, refund_status,
                               audit_remark, fail_reason, operator_id, refund_no, channel, refund_amount_cent,
                               third_refund_no, refund_payload, applied_at, audited_at, refunded_at, created_at, updated_at
                        from refund_apply
                        where id = ? and deleted = 0
                        limit 1
                        """,
                this::mapRefundApply,
                id
        );
        return rows.stream().findFirst();
    }

    public Optional<RefundApplyRecord> findByIdForUpdate(long id) {
        List<RefundApplyRecord> rows = jdbcTemplate.query("""
                        select id, order_id, order_no, user_id, reason_code, audit_status, refund_status,
                               audit_remark, fail_reason, operator_id, refund_no, channel, refund_amount_cent,
                               third_refund_no, refund_payload, applied_at, audited_at, refunded_at, created_at, updated_at
                        from refund_apply
                        where id = ? and deleted = 0
                        limit 1
                        for update
                        """,
                this::mapRefundApply,
                id
        );
        return rows.stream().findFirst();
    }

    public Optional<RefundApplyRecord> findLatestByOrderId(long orderId) {
        List<RefundApplyRecord> rows = jdbcTemplate.query("""
                        select id, order_id, order_no, user_id, reason_code, audit_status, refund_status,
                               audit_remark, fail_reason, operator_id, refund_no, channel, refund_amount_cent,
                               third_refund_no, refund_payload, applied_at, audited_at, refunded_at, created_at, updated_at
                        from refund_apply
                        where order_id = ? and deleted = 0
                        order by id desc
                        limit 1
                        """,
                this::mapRefundApply,
                orderId
        );
        return rows.stream().findFirst();
    }

    public Optional<RefundApplyRecord> findByRefundNoForUpdate(String refundNo) {
        List<RefundApplyRecord> rows = jdbcTemplate.query("""
                        select id, order_id, order_no, user_id, reason_code, audit_status, refund_status,
                               audit_remark, fail_reason, operator_id, refund_no, channel, refund_amount_cent,
                               third_refund_no, refund_payload, applied_at, audited_at, refunded_at, created_at, updated_at
                        from refund_apply
                        where refund_no = ? and deleted = 0
                        limit 1
                        for update
                        """,
                this::mapRefundApply,
                refundNo
        );
        return rows.stream().findFirst();
    }

    public Optional<RefundApplyRecord> findLatestByOrderIdForUpdate(long orderId) {
        List<RefundApplyRecord> rows = jdbcTemplate.query("""
                        select id, order_id, order_no, user_id, reason_code, audit_status, refund_status,
                               audit_remark, fail_reason, operator_id, refund_no, channel, refund_amount_cent,
                               third_refund_no, refund_payload, applied_at, audited_at, refunded_at, created_at, updated_at
                        from refund_apply
                        where order_id = ? and deleted = 0
                        order by id desc
                        limit 1
                        for update
                        """,
                this::mapRefundApply,
                orderId
        );
        return rows.stream().findFirst();
    }

    public List<RefundApplyRecord> findLatestByOrderIds(List<Long> orderIds) {
        List<Long> safeIds = deduplicateIds(orderIds);
        if (safeIds.isEmpty()) {
            return List.of();
        }
        List<Object> args = new ArrayList<>(safeIds);
        return jdbcTemplate.query("""
                        select ra.id, ra.order_id, ra.order_no, ra.user_id, ra.reason_code, ra.audit_status, ra.refund_status,
                               ra.audit_remark, ra.fail_reason, ra.operator_id, ra.refund_no, ra.channel, ra.refund_amount_cent,
                               ra.third_refund_no, ra.refund_payload, ra.applied_at, ra.audited_at, ra.refunded_at, ra.created_at, ra.updated_at
                        from refund_apply ra
                        join (
                            select order_id, max(id) as latest_id
                            from refund_apply
                            where deleted = 0
                              and order_id in (%s)
                            group by order_id
                        ) latest on latest.latest_id = ra.id
                        order by ra.id desc
                        """.formatted(placeholders(safeIds.size())),
                this::mapRefundApply,
                args.toArray()
        );
    }

    public void markRejected(long id, long operatorId, String auditRemark) {
        jdbcTemplate.update("""
                        update refund_apply
                        set audit_status = 3,
                            refund_status = 0,
                            audit_remark = ?,
                            operator_id = ?,
                            audited_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ? and deleted = 0
                        """,
                auditRemark,
                operatorId,
                id
        );
    }

    public void markRefunding(long id, long operatorId, String refundNo, int channel, int refundAmountCent, String auditRemark) {
        jdbcTemplate.update("""
                        update refund_apply
                        set audit_status = 2,
                            refund_status = 1,
                            audit_remark = ?,
                            operator_id = ?,
                            refund_no = ?,
                            channel = ?,
                            refund_amount_cent = ?,
                            audited_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ? and deleted = 0
                        """,
                auditRemark,
                operatorId,
                refundNo,
                channel,
                refundAmountCent,
                id
        );
    }

    public void markRefundSuccess(long id, long operatorId, String thirdRefundNo, String refundPayload) {
        jdbcTemplate.update("""
                        update refund_apply
                        set refund_status = 2,
                            operator_id = ?,
                            third_refund_no = ?,
                            refund_payload = ?,
                            fail_reason = null,
                            refunded_at = current_timestamp,
                            updated_at = current_timestamp
                        where id = ? and deleted = 0
                        """,
                operatorId,
                thirdRefundNo,
                refundPayload,
                id
        );
    }

    public void markRefundFailed(long id, long operatorId, String failReason, String refundPayload) {
        jdbcTemplate.update("""
                        update refund_apply
                        set refund_status = 3,
                            operator_id = ?,
                            fail_reason = ?,
                            refund_payload = ?,
                            updated_at = current_timestamp
                        where id = ? and deleted = 0
                        """,
                operatorId,
                failReason,
                refundPayload,
                id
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

    private RefundApplyRecord mapRefundApply(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp auditedAt = rs.getTimestamp("audited_at");
        Timestamp refundedAt = rs.getTimestamp("refunded_at");
        Object operatorId = rs.getObject("operator_id");
        Object channel = rs.getObject("channel");
        return new RefundApplyRecord(
                rs.getLong("id"),
                rs.getLong("order_id"),
                rs.getString("order_no"),
                rs.getLong("user_id"),
                rs.getString("reason_code"),
                rs.getInt("audit_status"),
                rs.getInt("refund_status"),
                rs.getString("audit_remark"),
                rs.getString("fail_reason"),
                operatorId == null ? null : ((Number) operatorId).longValue(),
                rs.getString("refund_no"),
                channel == null ? null : ((Number) channel).intValue(),
                rs.getInt("refund_amount_cent"),
                rs.getString("third_refund_no"),
                rs.getString("refund_payload"),
                rs.getTimestamp("applied_at").toLocalDateTime(),
                auditedAt == null ? null : auditedAt.toLocalDateTime(),
                refundedAt == null ? null : refundedAt.toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getTimestamp("updated_at").toLocalDateTime()
        );
    }
}
