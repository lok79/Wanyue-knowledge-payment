package com.wanyue.common.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.CourseOverviewRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.OrderItemRecord;
import com.wanyue.common.db.OrderRecord;
import com.wanyue.common.db.OrderRepository;
import com.wanyue.common.db.PaymentRecord;
import com.wanyue.common.db.PaymentRepository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.OrderDtos.OrderItemResponse;
import com.wanyue.common.dto.PaymentDtos.AlipayPrepayResponse;
import com.wanyue.common.dto.PaymentDtos.PayOrderStatusResponse;
import com.wanyue.common.dto.PaymentDtos.PrepayRequest;
import com.wanyue.common.dto.PaymentDtos.WechatPrepayResponse;
import com.wanyue.common.service.AlipayClient.AlipayPayPayload;
import com.wanyue.common.service.AlipayClient.AlipayQueryResult;
import com.wanyue.common.service.WechatPayClient.WechatCallbackPayload;
import com.wanyue.common.service.WechatPayClient.WechatTradeQueryResult;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class PaymentService {
    private static final int CHANNEL_WECHAT = 1;
    private static final int CHANNEL_ALIPAY = 2;
    private static final int ORDER_STATUS_PENDING = 0;
    private static final int ORDER_STATUS_PAID = 1;
    private static final int PAY_STATUS_PAYING = 1;
    private static final int PAY_STATUS_SUCCESS = 2;
    private static final int PAY_STATUS_FAILED = 3;
    private static final int PAY_STATUS_REFUNDED = 4;
    private static final DateTimeFormatter PAY_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final WechatPayClient wechatPayClient;
    private final WechatPayProperties wechatPayProperties;
    private final AlipayClient alipayClient;
    private final ObjectMapper objectMapper;
    private final UserMessageService userMessageService;

    public PaymentService(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            CourseRepository courseRepository,
            UserRepository userRepository,
            AuditRepository auditRepository,
            WechatPayClient wechatPayClient,
            WechatPayProperties wechatPayProperties,
            AlipayClient alipayClient,
            ObjectMapper objectMapper,
            UserMessageService userMessageService
    ) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.wechatPayClient = wechatPayClient;
        this.wechatPayProperties = wechatPayProperties;
        this.alipayClient = alipayClient;
        this.objectMapper = objectMapper;
        this.userMessageService = userMessageService;
    }

    @Transactional
    public WechatPrepayResponse createWechatPrepay(long userId, PrepayRequest request) {
        requireActiveUser(userId);
        String orderNo = request.orderNo().trim();
        OrderRecord order = orderRepository.findByOrderNoForUpdate(orderNo)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        if (order.userId() != userId) {
            throw AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在");
        }
        if (order.orderStatus() != ORDER_STATUS_PENDING) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "仅待支付订单可发起微信支付");
        }
        ensurePendingOrderPayable(order);
        if (order.payAmountCent() <= 0) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "订单金额不合法");
        }
        PaymentRecord payment = paymentRepository.findPendingByOrderNoForUpdate(orderNo, CHANNEL_WECHAT)
                .filter(item -> item.amountCent() == order.payAmountCent() && item.payStatus() != PAY_STATUS_SUCCESS)
                .orElseGet(() -> {
                    String payNo = generatePayNo(userId);
                    long paymentId = paymentRepository.createPayment(orderNo, payNo, CHANNEL_WECHAT, order.payAmountCent(), PAY_STATUS_PAYING);
                    return new PaymentRecord(paymentId, orderNo, payNo, null, CHANNEL_WECHAT, order.payAmountCent(), PAY_STATUS_PAYING, null, null, LocalDateTime.now());
                });
        orderRepository.markOrderPaying(order.id());
        auditRepository.record(
                userId,
                "PAY_WECHAT_PREPAY",
                "PAYMENT",
                payment.payNo(),
                null,
                safeJson(Map.of("orderNo", orderNo, "amountCent", order.payAmountCent())),
                RequestIdHolder.get()
        );
        if (wechatPayProperties.isLocalAutoSuccess()) {
            completeLocalMockPayment(order, payment);
            return new WechatPrepayResponse("WECHAT", payment.payNo(), order.payAmountCent(), wechatPayClient.buildPrepayParams(payment.payNo(), order.payAmountCent()));
        }
        String openId = userRepository.findWechatOpenIdByUserId(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "当前账号未绑定微信小程序身份，请先使用微信登录后再发起微信支付"));
        List<OrderItemRecord> orderItems = orderRepository.findItemsByOrderIds(List.of(order.id()));
        String description = buildWechatDescription(orderItems);
        return new WechatPrepayResponse(
                "WECHAT",
                payment.payNo(),
                order.payAmountCent(),
                wechatPayClient.createJsapiPrepay(payment.payNo(), orderNo, description, order.payAmountCent(), openId)
        );
    }

    @Transactional
    public AlipayPrepayResponse createAlipayPrepay(long userId, PrepayRequest request) {
        requireActiveUser(userId);
        String orderNo = request.orderNo().trim();
        OrderRecord order = orderRepository.findByOrderNoForUpdate(orderNo)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        if (order.userId() != userId) {
            throw AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在");
        }
        if (order.orderStatus() != ORDER_STATUS_PENDING) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "仅待支付订单可发起支付宝支付");
        }
        ensurePendingOrderPayable(order);
        if (order.payAmountCent() <= 0) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, "订单金额不合法");
        }
        PaymentRecord payment = paymentRepository.findPendingByOrderNoForUpdate(orderNo, CHANNEL_ALIPAY)
                .filter(item -> item.amountCent() == order.payAmountCent() && item.payStatus() != PAY_STATUS_SUCCESS)
                .orElseGet(() -> {
                    String payNo = generatePayNo(userId);
                    long paymentId = paymentRepository.createPayment(orderNo, payNo, CHANNEL_ALIPAY, order.payAmountCent(), PAY_STATUS_PAYING);
                    return new PaymentRecord(paymentId, orderNo, payNo, null, CHANNEL_ALIPAY, order.payAmountCent(), PAY_STATUS_PAYING, null, null, LocalDateTime.now());
                });
        orderRepository.markOrderPaying(order.id());
        List<OrderItemRecord> orderItems = orderRepository.findItemsByOrderIds(List.of(order.id()));
        String subject = orderItems.isEmpty() ? "云知课堂课程订单" : orderItems.get(0).courseTitle();
        AlipayPayPayload payload = alipayClient.buildWapPay(payment.payNo(), orderNo, subject, order.payAmountCent());
        auditRepository.record(
                userId,
                "PAY_ALIPAY_PREPAY",
                "PAYMENT",
                payment.payNo(),
                null,
                safeJson(Map.of("orderNo", orderNo, "amountCent", order.payAmountCent())),
                RequestIdHolder.get()
        );
        return new AlipayPrepayResponse("ALIPAY", payment.payNo(), order.payAmountCent(), payload.payUrl(), payload.payForm());
    }

    @Transactional
    public void handleWechatCallback(HttpHeaders headers, String body) {
        if (wechatPayProperties.queryOnlyMode()) {
            return;
        }
        WechatCallbackPayload callback = wechatPayClient.parseAndVerifyCallback(headers, body);
        if (callback.payNo() == null || callback.payNo().isBlank()) {
            throw AppException.badRequest(ErrorCodes.PAY_RECORD_NOT_FOUND, "微信回调缺少商户支付单号");
        }
        PaymentRecord payment = paymentRepository.findByPayNoForUpdate(callback.payNo())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.PAY_RECORD_NOT_FOUND, "支付记录不存在"));
        OrderRecord order = orderRepository.findByOrderNoForUpdate(payment.orderNo())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        if (payment.channel() != CHANNEL_WECHAT) {
            throw AppException.badRequest(ErrorCodes.PAY_RECORD_NOT_FOUND, "支付通道不匹配");
        }
        if (callback.amountCent() > 0 && callback.amountCent() != payment.amountCent()) {
            throw AppException.badRequest(ErrorCodes.PAY_AMOUNT_MISMATCH, "微信回调金额与支付记录不一致");
        }
        if (payment.payStatus() == PAY_STATUS_SUCCESS || order.orderStatus() == ORDER_STATUS_PAID) {
            grantAccess(order);
            return;
        }
        if (!callback.success()) {
            paymentRepository.markFailed(payment.id(), callback.transactionId(), callback.rawBody());
            auditRepository.record(
                    order.userId(),
                    "PAY_WECHAT_FAILED",
                    "PAYMENT",
                    payment.payNo(),
                    safeJson(Map.of("payStatus", payment.payStatus())),
                    safeJson(Map.of("tradeState", nullToEmpty(callback.tradeState()))),
                    RequestIdHolder.get()
            );
            return;
        }
        paymentRepository.markSuccess(payment.id(), callback.transactionId(), callback.rawBody());
        orderRepository.markOrderPaid(order.id());
        grantAccess(order);
        userMessageService.sendOrderMessage(order.userId(), order.id(), "订单支付成功", "订单已支付成功，课程权益已发放到你的账户。");
        auditRepository.record(
                order.userId(),
                "PAY_WECHAT_SUCCESS",
                "PAYMENT",
                payment.payNo(),
                safeJson(Map.of("orderStatus", order.orderStatus(), "payStatus", payment.payStatus())),
                safeJson(Map.of("orderStatus", ORDER_STATUS_PAID, "payStatus", PAY_STATUS_SUCCESS, "transactionId", nullToEmpty(callback.transactionId()))),
                RequestIdHolder.get()
        );
    }

    @Transactional
    public boolean handleAlipayCallback(Map<String, String> params) {
        if (!alipayClient.verifyNotify(params)) {
            throw AppException.badRequest(ErrorCodes.PAY_SIGNATURE_INVALID, "支付宝通知签名不合法");
        }
        String payNo = params.get("out_trade_no");
        if (payNo == null || payNo.isBlank()) {
            throw AppException.badRequest(ErrorCodes.PAY_RECORD_NOT_FOUND, "支付宝通知缺少商户支付单号");
        }
        PaymentRecord payment = paymentRepository.findByPayNoForUpdate(payNo)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.PAY_RECORD_NOT_FOUND, "支付记录不存在"));
        OrderRecord order = orderRepository.findByOrderNoForUpdate(payment.orderNo())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        if (payment.channel() != CHANNEL_ALIPAY) {
            throw AppException.badRequest(ErrorCodes.PAY_RECORD_NOT_FOUND, "支付通道不匹配");
        }
        int callbackAmountCent = parseAlipayAmountCent(params.get("total_amount"));
        if (callbackAmountCent > 0 && callbackAmountCent != payment.amountCent()) {
            throw AppException.badRequest(ErrorCodes.PAY_AMOUNT_MISMATCH, "支付宝通知金额与支付记录不一致");
        }
        if (payment.payStatus() == PAY_STATUS_SUCCESS || order.orderStatus() == ORDER_STATUS_PAID) {
            grantAccess(order);
            return true;
        }
        String tradeStatus = params.getOrDefault("trade_status", "");
        if (!"TRADE_SUCCESS".equals(tradeStatus) && !"TRADE_FINISHED".equals(tradeStatus)) {
            paymentRepository.markFailed(payment.id(), params.get("trade_no"), safeJson(params));
            return true;
        }
        paymentRepository.markSuccess(payment.id(), params.get("trade_no"), safeJson(params));
        orderRepository.markOrderPaid(order.id());
        grantAccess(order);
        userMessageService.sendOrderMessage(order.userId(), order.id(), "订单支付成功", "订单已支付成功，课程权益已发放到你的账户。");
        auditRepository.record(
                order.userId(),
                "PAY_ALIPAY_SUCCESS",
                "PAYMENT",
                payment.payNo(),
                safeJson(Map.of("orderStatus", order.orderStatus(), "payStatus", payment.payStatus())),
                safeJson(Map.of("orderStatus", ORDER_STATUS_PAID, "payStatus", PAY_STATUS_SUCCESS, "tradeNo", nullToEmpty(params.get("trade_no")))),
                RequestIdHolder.get()
        );
        return true;
    }

    public PayOrderStatusResponse getOrderStatus(long userId, String orderNo) {
        requireActiveUser(userId);
        OrderRecord order = orderRepository.findByOrderNoAndUserId(orderNo.trim(), userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        String statusMessage = maybeCloseUnavailablePendingOrder(order);
        if (statusMessage != null) {
            order = orderRepository.findByOrderNo(order.orderNo()).orElse(order);
        }
        PaymentRecord payment = paymentRepository.findLatestByOrderNo(order.orderNo()).orElse(null);
        return buildOrderStatusResponse(userId, order, payment, statusMessage);
    }

    @Transactional
    public PayOrderStatusResponse reconcileAlipayOrder(long userId, String orderNo) {
        requireActiveUser(userId);
        OrderRecord order = orderRepository.findByOrderNoForUpdate(orderNo.trim())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        if (order.userId() != userId) {
            throw AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在");
        }
        PaymentRecord payment = paymentRepository.findLatestByOrderNoForUpdate(order.orderNo()).orElse(null);
        if (payment == null || payment.channel() != CHANNEL_ALIPAY || payment.payStatus() == PAY_STATUS_SUCCESS || order.orderStatus() == ORDER_STATUS_PAID) {
            return buildOrderStatusResponse(userId, order, payment, null);
        }
        String statusMessage = maybeCloseUnavailablePendingOrder(order);
        if (statusMessage != null) {
            OrderRecord closedOrder = orderRepository.findByOrderNo(order.orderNo()).orElse(order);
            PaymentRecord latestPayment = paymentRepository.findLatestByOrderNo(order.orderNo()).orElse(payment);
            return buildOrderStatusResponse(userId, closedOrder, latestPayment, statusMessage);
        }
        AlipayQueryResult query = alipayClient.queryTrade(payment.payNo());
        if (query.success()) {
            int queryAmountCent = parseAlipayAmountCent(query.totalAmount());
            if (queryAmountCent > 0 && queryAmountCent != payment.amountCent()) {
                throw AppException.badRequest(ErrorCodes.PAY_AMOUNT_MISMATCH, "支付宝查单金额与支付记录不一致");
            }
            paymentRepository.markSuccess(payment.id(), query.tradeNo(), safeJson(Map.of(
                    "source", "alipay.trade.query",
                    "tradeStatus", query.tradeStatus(),
                    "totalAmount", query.totalAmount()
            )));
            orderRepository.markOrderPaid(order.id());
            grantAccess(order);
            userMessageService.sendOrderMessage(order.userId(), order.id(), "订单支付成功", "订单已支付成功，课程权益已发放到你的账户。");
            auditRepository.record(
                    order.userId(),
                    "PAY_ALIPAY_RECONCILE_SUCCESS",
                    "PAYMENT",
                    payment.payNo(),
                    safeJson(Map.of("orderStatus", order.orderStatus(), "payStatus", payment.payStatus())),
                    safeJson(Map.of("orderStatus", ORDER_STATUS_PAID, "payStatus", PAY_STATUS_SUCCESS, "tradeNo", nullToEmpty(query.tradeNo()))),
                    RequestIdHolder.get()
            );
            OrderRecord paidOrder = orderRepository.findByOrderNo(order.orderNo()).orElse(order);
            PaymentRecord paidPayment = paymentRepository.findLatestByOrderNo(order.orderNo()).orElse(payment);
            return buildOrderStatusResponse(userId, paidOrder, paidPayment, null);
        }
        if (query.terminalFailure()) {
            paymentRepository.markFailed(payment.id(), query.tradeNo(), safeJson(Map.of(
                    "source", "alipay.trade.query",
                    "tradeStatus", query.tradeStatus(),
                    "msg", query.msg()
            )));
            PaymentRecord failedPayment = paymentRepository.findLatestByOrderNo(order.orderNo()).orElse(payment);
            return buildOrderStatusResponse(userId, order, failedPayment, null);
        }
        return buildOrderStatusResponse(userId, order, payment, null);
    }

    @Transactional
    public PayOrderStatusResponse reconcileWechatOrder(long userId, String orderNo) {
        requireActiveUser(userId);
        OrderRecord order = orderRepository.findByOrderNoForUpdate(orderNo.trim())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
        if (order.userId() != userId) {
            throw AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在");
        }
        PaymentRecord payment = paymentRepository.findLatestByOrderNoForUpdate(order.orderNo()).orElse(null);
        if (payment == null || payment.channel() != CHANNEL_WECHAT || payment.payStatus() == PAY_STATUS_SUCCESS || order.orderStatus() == ORDER_STATUS_PAID) {
            return buildOrderStatusResponse(userId, order, payment, null);
        }
        String statusMessage = maybeCloseUnavailablePendingOrder(order);
        if (statusMessage != null) {
            OrderRecord closedOrder = orderRepository.findByOrderNo(order.orderNo()).orElse(order);
            PaymentRecord latestPayment = paymentRepository.findLatestByOrderNo(order.orderNo()).orElse(payment);
            return buildOrderStatusResponse(userId, closedOrder, latestPayment, statusMessage);
        }
        WechatTradeQueryResult query = wechatPayClient.queryTrade(payment.payNo());
        if (query.success()) {
            if (query.amountCent() > 0 && query.amountCent() != payment.amountCent()) {
                throw AppException.badRequest(ErrorCodes.PAY_AMOUNT_MISMATCH, "微信查单金额与支付记录不一致");
            }
            paymentRepository.markSuccess(payment.id(), query.transactionId(), query.rawBody());
            orderRepository.markOrderPaid(order.id());
            grantAccess(order);
            userMessageService.sendOrderMessage(order.userId(), order.id(), "订单支付成功", "订单已支付成功，课程权益已发放到你的账户。");
            auditRepository.record(
                    order.userId(),
                    "PAY_WECHAT_RECONCILE_SUCCESS",
                    "PAYMENT",
                    payment.payNo(),
                    safeJson(Map.of("orderStatus", order.orderStatus(), "payStatus", payment.payStatus())),
                    safeJson(Map.of("orderStatus", ORDER_STATUS_PAID, "payStatus", PAY_STATUS_SUCCESS, "transactionId", nullToEmpty(query.transactionId()))),
                    RequestIdHolder.get()
            );
            OrderRecord paidOrder = orderRepository.findByOrderNo(order.orderNo()).orElse(order);
            PaymentRecord paidPayment = paymentRepository.findLatestByOrderNo(order.orderNo()).orElse(payment);
            return buildOrderStatusResponse(userId, paidOrder, paidPayment, null);
        }
        if (query.terminalFailure()) {
            paymentRepository.markFailed(payment.id(), query.transactionId(), query.rawBody());
            PaymentRecord failedPayment = paymentRepository.findLatestByOrderNo(order.orderNo()).orElse(payment);
            return buildOrderStatusResponse(userId, order, failedPayment, null);
        }
        return buildOrderStatusResponse(userId, order, payment, null);
    }

    private PayOrderStatusResponse buildOrderStatusResponse(long userId, OrderRecord order, PaymentRecord payment, String statusMessage) {
        List<OrderItemRecord> orderItems = orderRepository.findItemsByOrderIds(List.of(order.id()));
        List<Long> courseIds = orderItems.stream().map(OrderItemRecord::courseId).toList();
        boolean accessGranted = !courseIds.isEmpty() && paymentRepository.countGrantedAccess(userId, courseIds) >= courseIds.size();
        int visiblePayStatus = order.payStatus() == PAY_STATUS_SUCCESS
                ? PAY_STATUS_SUCCESS
                : order.payStatus() == PAY_STATUS_REFUNDED
                ? PAY_STATUS_REFUNDED
                : payment == null ? order.payStatus() : payment.payStatus();
        return new PayOrderStatusResponse(
                order.orderNo(),
                order.orderStatus(),
                visiblePayStatus,
                statusMessage,
                payment == null ? null : payment.channel(),
                order.payAmountCent(),
                payment == null ? null : payment.payNo(),
                payment == null ? null : payment.thirdTradeNo(),
                accessGranted,
                orderItems.stream()
                        .map(item -> new OrderItemResponse(item.courseId(), item.courseTitle(), item.priceCent()))
                .toList()
        );
    }

    private void ensurePendingOrderPayable(OrderRecord order) {
        String statusMessage = maybeCloseUnavailablePendingOrder(order);
        if (statusMessage != null) {
            throw AppException.badRequest(ErrorCodes.PAY_ORDER_INVALID, statusMessage);
        }
    }

    private String maybeCloseUnavailablePendingOrder(OrderRecord order) {
        if (order.orderStatus() != ORDER_STATUS_PENDING) {
            return null;
        }
        List<OrderItemRecord> orderItems = orderRepository.findItemsByOrderIds(List.of(order.id()));
        String unavailableCourseTitle = resolveUnavailableCourseTitle(orderItems);
        if (unavailableCourseTitle == null) {
            return null;
        }
        int updatedRows = orderRepository.closePendingOrder(order.id(), order.userId());
        if (updatedRows > 0) {
            userMessageService.sendOrderMessage(
                    order.userId(),
                    order.id(),
                    "订单已自动关闭",
                    "《" + unavailableCourseTitle + "》已停售，当前待支付订单已自动关闭。"
            );
            auditRepository.record(
                    order.userId(),
                    "ORDER_AUTO_CLOSE_STOP_SALE",
                    "ORDER",
                    String.valueOf(order.id()),
                    safeJson(Map.of("orderStatus", order.orderStatus(), "orderNo", order.orderNo())),
                    safeJson(Map.of("orderStatus", 2, "reason", "COURSE_STOP_SALE", "courseTitle", unavailableCourseTitle)),
                    RequestIdHolder.get()
            );
        }
        return "当前课程已停售，订单已自动关闭，请重新选择课程。";
    }

    private String resolveUnavailableCourseTitle(List<OrderItemRecord> orderItems) {
        for (OrderItemRecord item : orderItems) {
            CourseOverviewRecord course = courseRepository.findCourseById(item.courseId()).orElse(null);
            if (course == null || course.status() != 2 || course.saleStatus() != 1) {
                return item.courseTitle();
            }
        }
        return null;
    }

    private void grantAccess(OrderRecord order) {
        List<OrderItemRecord> orderItems = orderRepository.findItemsByOrderIds(List.of(order.id()));
        paymentRepository.grantCourseAccess(order.userId(), order.id(), orderItems.stream().map(OrderItemRecord::courseId).toList());
    }

    private void completeLocalMockPayment(OrderRecord order, PaymentRecord payment) {
        paymentRepository.markSuccess(payment.id(), "LOCAL_MOCK_" + payment.payNo(), "{\"localAutoSuccess\":true}");
        orderRepository.markOrderPaid(order.id());
        grantAccess(order);
        userMessageService.sendOrderMessage(order.userId(), order.id(), "订单支付成功", "订单已支付成功，课程权益已发放到你的账户。");
        auditRepository.record(
                order.userId(),
                "PAY_WECHAT_LOCAL_SUCCESS",
                "PAYMENT",
                payment.payNo(),
                safeJson(Map.of("orderStatus", order.orderStatus(), "payStatus", payment.payStatus())),
                safeJson(Map.of("orderStatus", ORDER_STATUS_PAID, "payStatus", PAY_STATUS_SUCCESS)),
                RequestIdHolder.get()
        );
    }

    private String buildWechatDescription(List<OrderItemRecord> orderItems) {
        if (orderItems == null || orderItems.isEmpty()) {
            return "云知课堂课程订单";
        }
        if (orderItems.size() == 1) {
            return orderItems.get(0).courseTitle();
        }
        return orderItems.get(0).courseTitle() + "等" + orderItems.size() + "门课程";
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private String generatePayNo(long userId) {
        return "P" + PAY_NO_FORMATTER.format(LocalDateTime.now())
                + String.format("%03d", Math.abs(userId % 1000))
                + ThreadLocalRandom.current().nextInt(1000, 10000);
    }

    private int parseAlipayAmountCent(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        return new BigDecimal(value).movePointRight(2).intValue();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
