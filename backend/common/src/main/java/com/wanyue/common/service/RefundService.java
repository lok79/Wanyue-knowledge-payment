package com.wanyue.common.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.api.RoleConstants;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.OrderItemRecord;
import com.wanyue.common.db.OrderRecord;
import com.wanyue.common.db.OrderRepository;
import com.wanyue.common.db.PaymentRecord;
import com.wanyue.common.db.PaymentRepository;
import com.wanyue.common.db.RefundApplyRecord;
import com.wanyue.common.db.RefundRepository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.M09Dtos.AdminRefundAuditRequest;
import com.wanyue.common.dto.OrderDtos.RefundApplyRequest;
import com.wanyue.common.dto.OrderDtos.RefundApplySummaryResponse;
import com.wanyue.common.service.AlipayClient.AlipayRefundResult;
import com.wanyue.common.service.WechatPayClient.WechatRefundQueryResult;
import com.wanyue.common.service.WechatPayClient.WechatRefundResult;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class RefundService {
    public static final int AUDIT_STATUS_PENDING = 1;
    public static final int AUDIT_STATUS_APPROVED = 2;
    public static final int AUDIT_STATUS_REJECTED = 3;
    public static final int REFUND_STATUS_NONE = 0;
    public static final int REFUND_STATUS_PROCESSING = 1;
    public static final int REFUND_STATUS_SUCCESS = 2;
    public static final int REFUND_STATUS_FAILED = 3;

    private static final int ORDER_STATUS_PAID = 1;
    private static final int ORDER_STATUS_REFUNDED = 3;
    private static final int PAY_STATUS_SUCCESS = 2;
    private static final int CHANNEL_WECHAT = 1;
    private static final int CHANNEL_ALIPAY = 2;
    private static final DateTimeFormatter REFUND_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final RefundRepository refundRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final AlipayClient alipayClient;
    private final WechatPayClient wechatPayClient;
    private final ObjectMapper objectMapper;
    private final UserMessageService userMessageService;
    private final LearningPlanFlowService learningPlanFlowService;

    public RefundService(
            RefundRepository refundRepository,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            UserRepository userRepository,
            AuditRepository auditRepository,
            AlipayClient alipayClient,
            WechatPayClient wechatPayClient,
            ObjectMapper objectMapper,
            UserMessageService userMessageService,
            LearningPlanFlowService learningPlanFlowService
    ) {
        this.refundRepository = refundRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.alipayClient = alipayClient;
        this.wechatPayClient = wechatPayClient;
        this.objectMapper = objectMapper;
        this.userMessageService = userMessageService;
        this.learningPlanFlowService = learningPlanFlowService;
    }

    @Transactional
    public RefundApplySummaryResponse applyRefund(long userId, long orderId, RefundApplyRequest request) {
        requireActiveUser(userId);
        OrderRecord order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        validateRefundableOrder(order);
        PaymentRecord payment = paymentRepository.findLatestByOrderNo(order.orderNo())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.PAY_RECORD_NOT_FOUND, "支付记录不存在"));
        if (!supportedRefundChannel(payment.channel()) || payment.payStatus() != PAY_STATUS_SUCCESS) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "当前订单支付通道暂不支持退款");
        }
        RefundApplyRecord latest = refundRepository.findLatestByOrderIdForUpdate(order.id()).orElse(null);
        if (latest != null && latest.auditStatus() != AUDIT_STATUS_REJECTED) {
            throw AppException.badRequest(ErrorCodes.REFUND_APPLY_EXISTS, "当前订单已有处理中或已完成的退款申请");
        }
        String reasonCode = request.reasonCode().trim();
        long applyId = refundRepository.createApply(order.id(), order.orderNo(), userId, reasonCode, order.payAmountCent());
        RefundApplyRecord created = refundRepository.findById(applyId).orElseThrow();
        auditRepository.record(
                userId,
                "REFUND_APPLY_CREATE",
                "REFUND_APPLY",
                String.valueOf(applyId),
                null,
                safeJson(Map.of("orderNo", order.orderNo(), "reasonCode", reasonCode)),
                RequestIdHolder.get()
        );
        userMessageService.sendOrderMessage(userId, order.id(), "退款申请已提交", "退款申请已提交，等待管理员审核。");
        return toSummary(created);
    }

    @Transactional
    public RefundApplySummaryResponse auditRefundApply(long operatorId, String roleType, long applyId, AdminRefundAuditRequest request) {
        ensureAdmin(roleType);
        RefundApplyRecord apply = refundRepository.findByIdForUpdate(applyId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.REFUND_APPLY_NOT_FOUND, "退款申请不存在"));
        if (apply.auditStatus() != AUDIT_STATUS_PENDING) {
            throw AppException.badRequest(ErrorCodes.REFUND_APPLY_INVALID, "当前退款申请已处理");
        }
        OrderRecord order = orderRepository.findByOrderNoForUpdate(apply.orderNo())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        validateRefundableOrder(order);
        PaymentRecord payment = paymentRepository.findLatestByOrderNoForUpdate(order.orderNo())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.PAY_RECORD_NOT_FOUND, "支付记录不存在"));
        if (!supportedRefundChannel(payment.channel()) || payment.payStatus() != PAY_STATUS_SUCCESS) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "当前订单支付通道暂不支持退款");
        }
        String action = request.action().trim();
        String remark = trimToNull(request.remark());
        if ("REJECT".equals(action)) {
            refundRepository.markRejected(apply.id(), operatorId, remark);
            RefundApplyRecord rejected = refundRepository.findById(apply.id()).orElseThrow();
            userMessageService.sendOrderMessage(order.userId(), order.id(), "退款申请已驳回", "退款申请未通过审核，请查看订单详情了解最新状态。");
            auditRepository.record(
                    operatorId,
                    "REFUND_APPLY_REJECT",
                    "REFUND_APPLY",
                    String.valueOf(apply.id()),
                    safeJson(Map.of("auditStatus", apply.auditStatus(), "refundStatus", apply.refundStatus())),
                    safeJson(Map.of("auditStatus", AUDIT_STATUS_REJECTED, "refundStatus", REFUND_STATUS_NONE, "remark", remark)),
                    RequestIdHolder.get()
            );
            return toSummary(rejected);
        }

        String refundNo = generateRefundNo(order.userId());
        try {
            refundRepository.markRefunding(apply.id(), operatorId, refundNo, payment.channel(), order.payAmountCent(), remark);
            if (payment.channel() == CHANNEL_ALIPAY) {
                return handleAlipayRefund(order, payment, apply, operatorId, refundNo);
            }
            if (payment.channel() == CHANNEL_WECHAT) {
                return handleWechatRefund(order, payment, apply, operatorId, refundNo);
            }
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "当前订单支付通道暂不支持退款");
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            refundRepository.markRefundFailed(apply.id(), operatorId, ex.getMessage(), "{}");
            throw AppException.badRequest(ErrorCodes.PAY_REFUND_FAILED, "退款失败: " + ex.getMessage());
        }
    }

    @Transactional
    public RefundApplySummaryResponse reconcileRefundApply(long operatorId, String roleType, long applyId) {
        ensureAdmin(roleType);
        RefundApplyRecord apply = refundRepository.findByIdForUpdate(applyId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.REFUND_APPLY_NOT_FOUND, "退款申请不存在"));
        if (apply.refundStatus() != REFUND_STATUS_PROCESSING || apply.refundNo() == null || apply.refundNo().isBlank()) {
            return toSummary(apply);
        }
        if (apply.channel() == null || apply.channel() != CHANNEL_WECHAT) {
            return toSummary(apply);
        }
        OrderRecord order = orderRepository.findByOrderNoForUpdate(apply.orderNo())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        PaymentRecord payment = paymentRepository.findLatestByOrderNoForUpdate(order.orderNo())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.PAY_RECORD_NOT_FOUND, "支付记录不存在"));
        WechatRefundQueryResult result = wechatPayClient.queryRefund(apply.refundNo());
        if (result.success()) {
            completeRefundSuccess(order, apply, operatorId, result.refundId(), result.rawBody());
            RefundApplyRecord refunded = refundRepository.findById(apply.id()).orElseThrow();
            auditRepository.record(
                    operatorId,
                    "REFUND_APPLY_RECONCILE_SUCCESS",
                    "REFUND_APPLY",
                    String.valueOf(apply.id()),
                    safeJson(Map.of("refundStatus", apply.refundStatus())),
                    safeJson(Map.of("refundStatus", REFUND_STATUS_SUCCESS, "refundNo", apply.refundNo())),
                    RequestIdHolder.get()
            );
            return toSummary(refunded);
        }
        if (result.terminalFailure()) {
            refundRepository.markRefundFailed(apply.id(), operatorId, "微信退款状态: " + result.status(), result.rawBody());
            RefundApplyRecord failed = refundRepository.findById(apply.id()).orElseThrow();
            auditRepository.record(
                    operatorId,
                    "REFUND_APPLY_RECONCILE_FAILED",
                    "REFUND_APPLY",
                    String.valueOf(apply.id()),
                    safeJson(Map.of("refundStatus", apply.refundStatus())),
                    safeJson(Map.of("refundStatus", REFUND_STATUS_FAILED, "refundNo", apply.refundNo(), "status", result.status())),
                    RequestIdHolder.get()
            );
            return toSummary(failed);
        }
        return toSummary(refundRepository.findById(apply.id()).orElseThrow());
    }

    public RefundApplySummaryResponse toSummary(RefundApplyRecord record) {
        if (record == null) {
            return null;
        }
        return new RefundApplySummaryResponse(
                record.id(),
                record.reasonCode(),
                reasonLabel(record.reasonCode()),
                record.auditStatus(),
                record.refundStatus(),
                record.auditRemark(),
                record.failReason(),
                record.appliedAt(),
                record.auditedAt(),
                record.refundedAt(),
                record.updatedAt()
        );
    }

    public boolean canApplyRefund(OrderRecord order, PaymentRecord payment, RefundApplyRecord latestApply) {
        return order != null
                && payment != null
                && order.orderStatus() == ORDER_STATUS_PAID
                && order.payStatus() == PAY_STATUS_SUCCESS
                && order.payAmountCent() > 0
                && supportedRefundChannel(payment.channel())
                && payment.payStatus() == PAY_STATUS_SUCCESS
                && (latestApply == null || latestApply.auditStatus() == AUDIT_STATUS_REJECTED);
    }

    public String reasonLabel(String reasonCode) {
        return switch (reasonCode) {
            case "TOO_DIFFICULT" -> "课程难度太大";
            case "NOT_AS_EXPECTED" -> "课程与预期不符";
            case "NO_TIME_TO_LEARN" -> "近期无时间学习";
            case "CONTENT_QUALITY" -> "内容质量不满意";
            default -> "其他原因";
        };
    }

    private void validateRefundableOrder(OrderRecord order) {
        if (order.orderStatus() == ORDER_STATUS_REFUNDED) {
            throw AppException.badRequest(ErrorCodes.ORDER_STATUS_INVALID, "订单已退款");
        }
        if (order.orderStatus() != ORDER_STATUS_PAID || order.payStatus() != PAY_STATUS_SUCCESS) {
            throw AppException.badRequest(ErrorCodes.ORDER_STATUS_INVALID, "仅已支付订单可申请退款");
        }
        if (order.payAmountCent() <= 0) {
            throw AppException.badRequest(ErrorCodes.ORDER_STATUS_INVALID, "免费订单无需退款");
        }
    }

    private RefundApplySummaryResponse handleAlipayRefund(OrderRecord order, PaymentRecord payment, RefundApplyRecord apply, long operatorId, String refundNo) {
        AlipayRefundResult result = alipayClient.refundTrade(payment.payNo(), refundNo, order.payAmountCent(), reasonLabel(apply.reasonCode()));
        if (!result.success()) {
            refundRepository.markRefundFailed(apply.id(), operatorId, result.msg(), result.rawBody());
            throw AppException.badRequest(ErrorCodes.PAY_REFUND_FAILED, "支付宝退款失败: " + nullToDefault(result.msg(), "请稍后重试"));
        }
        completeRefundSuccess(order, apply, operatorId, result.tradeNo(), result.rawBody());
        RefundApplyRecord refunded = refundRepository.findById(apply.id()).orElseThrow();
        auditRepository.record(
                operatorId,
                "REFUND_APPLY_APPROVE",
                "REFUND_APPLY",
                String.valueOf(apply.id()),
                safeJson(Map.of("auditStatus", apply.auditStatus(), "refundStatus", apply.refundStatus())),
                safeJson(Map.of(
                        "auditStatus", AUDIT_STATUS_APPROVED,
                        "refundStatus", REFUND_STATUS_SUCCESS,
                        "refundNo", refundNo,
                        "channel", CHANNEL_ALIPAY,
                        "orderStatus", ORDER_STATUS_REFUNDED
                )),
                RequestIdHolder.get()
        );
        return toSummary(refunded);
    }

    private RefundApplySummaryResponse handleWechatRefund(OrderRecord order, PaymentRecord payment, RefundApplyRecord apply, long operatorId, String refundNo) {
        WechatRefundResult result = wechatPayClient.refundTrade(payment.payNo(), refundNo, order.payAmountCent(), order.payAmountCent(), reasonLabel(apply.reasonCode()));
        if (result.success()) {
            completeRefundSuccess(order, apply, operatorId, result.refundId(), result.rawBody());
            RefundApplyRecord refunded = refundRepository.findById(apply.id()).orElseThrow();
            auditRepository.record(
                    operatorId,
                    "REFUND_APPLY_APPROVE",
                    "REFUND_APPLY",
                    String.valueOf(apply.id()),
                    safeJson(Map.of("auditStatus", apply.auditStatus(), "refundStatus", apply.refundStatus())),
                    safeJson(Map.of(
                            "auditStatus", AUDIT_STATUS_APPROVED,
                            "refundStatus", REFUND_STATUS_SUCCESS,
                            "refundNo", refundNo,
                            "channel", CHANNEL_WECHAT,
                            "orderStatus", ORDER_STATUS_REFUNDED
                    )),
                    RequestIdHolder.get()
            );
            return toSummary(refunded);
        }
        if (result.processing()) {
            userMessageService.sendOrderMessage(order.userId(), order.id(), "退款处理中", "退款申请已通过，微信退款正在处理中，请稍后查看订单状态。");
            auditRepository.record(
                    operatorId,
                    "REFUND_APPLY_APPROVE_PROCESSING",
                    "REFUND_APPLY",
                    String.valueOf(apply.id()),
                    safeJson(Map.of("auditStatus", apply.auditStatus(), "refundStatus", apply.refundStatus())),
                    safeJson(Map.of(
                            "auditStatus", AUDIT_STATUS_APPROVED,
                            "refundStatus", REFUND_STATUS_PROCESSING,
                            "refundNo", refundNo,
                            "channel", CHANNEL_WECHAT
                    )),
                    RequestIdHolder.get()
            );
            return toSummary(refundRepository.findById(apply.id()).orElseThrow());
        }
        refundRepository.markRefundFailed(apply.id(), operatorId, "微信退款状态: " + result.status(), result.rawBody());
        throw AppException.badRequest(ErrorCodes.PAY_REFUND_FAILED, "微信退款失败: " + nullToDefault(result.status(), "请稍后重试"));
    }

    private void completeRefundSuccess(OrderRecord order, RefundApplyRecord apply, long operatorId, String thirdRefundNo, String refundPayload) {
        int updated = orderRepository.markOrderRefunded(order.id());
        if (updated <= 0 && order.orderStatus() != ORDER_STATUS_REFUNDED) {
            refundRepository.markRefundFailed(apply.id(), operatorId, "订单状态已变化，无法标记退款", refundPayload);
            throw AppException.badRequest(ErrorCodes.ORDER_STATUS_INVALID, "当前订单状态不支持退款");
        }
        List<OrderItemRecord> items = orderRepository.findItemsByOrderIds(List.of(order.id()));
        List<Long> refundedCourseIds = items.stream().map(OrderItemRecord::courseId).toList();
        paymentRepository.revokeCourseAccess(order.userId(), order.id(), refundedCourseIds);
        learningPlanFlowService.onCoursesAccessRevoked(order.userId(), refundedCourseIds);
        refundRepository.markRefundSuccess(apply.id(), operatorId, thirdRefundNo, refundPayload);
        userMessageService.sendOrderMessage(order.userId(), order.id(), "退款已完成", "订单退款已完成，课程访问权限已回收。");
    }

    private boolean supportedRefundChannel(int channel) {
        return channel == CHANNEL_ALIPAY || channel == CHANNEL_WECHAT;
    }

    private void ensureAdmin(String roleType) {
        if (!RoleConstants.ADMIN.equals(roleType)) {
            throw AppException.forbidden(ErrorCodes.ROLE_FORBIDDEN, "仅管理员可执行退款审核");
        }
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private String generateRefundNo(long userId) {
        return "R" + REFUND_NO_FORMATTER.format(LocalDateTime.now())
                + String.format("%03d", Math.abs(userId % 1000))
                + ThreadLocalRandom.current().nextInt(1000, 10000);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String nullToDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
