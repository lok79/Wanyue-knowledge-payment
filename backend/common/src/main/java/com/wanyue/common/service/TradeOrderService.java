package com.wanyue.common.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import com.wanyue.common.db.AuditRepository;
import com.wanyue.common.db.CartItemRecord;
import com.wanyue.common.db.CartRepository;
import com.wanyue.common.db.CourseOverviewRecord;
import com.wanyue.common.db.CourseRepository;
import com.wanyue.common.db.OrderItemRecord;
import com.wanyue.common.db.OrderRecord;
import com.wanyue.common.db.OrderRepository;
import com.wanyue.common.db.PaymentRecord;
import com.wanyue.common.db.PaymentRepository;
import com.wanyue.common.db.RefundApplyRecord;
import com.wanyue.common.db.RefundRepository;
import com.wanyue.common.db.UserRecord;
import com.wanyue.common.db.UserRepository;
import com.wanyue.common.dto.OrderDtos.ActionResponse;
import com.wanyue.common.dto.OrderDtos.CartAddRequest;
import com.wanyue.common.dto.OrderDtos.CartBatchDeleteRequest;
import com.wanyue.common.dto.OrderDtos.CartItemResponse;
import com.wanyue.common.dto.OrderDtos.CartListResponse;
import com.wanyue.common.dto.OrderDtos.CartUpdateRequest;
import com.wanyue.common.dto.OrderDtos.OrderCreateRequest;
import com.wanyue.common.dto.OrderDtos.OrderDetailResponse;
import com.wanyue.common.dto.OrderDtos.OrderItemResponse;
import com.wanyue.common.dto.OrderDtos.OrderListResponse;
import com.wanyue.common.dto.OrderDtos.RefundApplyRequest;
import com.wanyue.common.dto.OrderDtos.OrderSummaryResponse;
import com.wanyue.common.web.RequestIdHolder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
public class TradeOrderService {
    private static final int ORDER_STATUS_PENDING = 0;
    private static final int ORDER_STATUS_CLOSED = 2;
    private static final int PAY_STATUS_UNPAID = 0;
    private static final DateTimeFormatter ORDER_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final CartRepository cartRepository;
    private final OrderRepository orderRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final AuditRepository auditRepository;
    private final ObjectMapper objectMapper;
    private final OrderProperties orderProperties;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final RefundService refundService;
    private final UserMessageService userMessageService;

    public TradeOrderService(
            CartRepository cartRepository,
            OrderRepository orderRepository,
            CourseRepository courseRepository,
            UserRepository userRepository,
            AuditRepository auditRepository,
            ObjectMapper objectMapper,
            OrderProperties orderProperties,
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            RefundService refundService,
            UserMessageService userMessageService
    ) {
        this.cartRepository = cartRepository;
        this.orderRepository = orderRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.objectMapper = objectMapper;
        this.orderProperties = orderProperties;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.refundService = refundService;
        this.userMessageService = userMessageService;
    }

    @Transactional
    public CartItemResponse addCartItem(long userId, CartAddRequest request) {
        requireActiveUser(userId);
        CourseOverviewRecord course = requireOrderableCourse(request.courseId());
        cartRepository.saveOrSelect(userId, course.id());
        CartItemRecord item = cartRepository.findByUserAndCourseId(userId, course.id())
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.CART_ITEM_NOT_FOUND, "购物车条目不存在"));
        auditRepository.record(
                userId,
                "CART_ADD",
                "CART_ITEM",
                String.valueOf(item.id()),
                null,
                safeJson(Map.of("courseId", course.id(), "title", course.title())),
                RequestIdHolder.get()
        );
        return toCartItemResponse(item);
    }

    public CartListResponse getCartItems(long userId) {
        requireActiveUser(userId);
        closeExpiredOrders();
        List<CartItemRecord> items = cartRepository.findByUserId(userId);
        List<CartItemResponse> list = items.stream().map(this::toCartItemResponse).toList();
        long selectedCount = items.stream().filter(CartItemRecord::selected).filter(this::isOrderable).count();
        int selectedAmountCent = items.stream()
                .filter(CartItemRecord::selected)
                .filter(this::isOrderable)
                .mapToInt(CartItemRecord::priceCent)
                .sum();
        return new CartListResponse(list, list.size(), selectedCount, selectedAmountCent);
    }

    @Transactional
    public CartItemResponse updateCartItem(long userId, long itemId, CartUpdateRequest request) {
        requireActiveUser(userId);
        CartItemRecord current = requireCartItem(userId, itemId);
        cartRepository.updateSelected(userId, itemId, Boolean.TRUE.equals(request.selected()));
        CartItemRecord updated = cartRepository.findById(userId, itemId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.CART_ITEM_NOT_FOUND, "购物车条目不存在"));
        auditRepository.record(
                userId,
                "CART_UPDATE",
                "CART_ITEM",
                String.valueOf(itemId),
                safeJson(Map.of("selected", current.selected())),
                safeJson(Map.of("selected", updated.selected())),
                RequestIdHolder.get()
        );
        return toCartItemResponse(updated);
    }

    @Transactional
    public ActionResponse deleteCartItem(long userId, long itemId) {
        requireActiveUser(userId);
        CartItemRecord current = requireCartItem(userId, itemId);
        cartRepository.deleteById(userId, itemId);
        auditRepository.record(
                userId,
                "CART_DELETE",
                "CART_ITEM",
                String.valueOf(itemId),
                safeJson(Map.of("courseId", current.courseId(), "selected", current.selected())),
                null,
                RequestIdHolder.get()
        );
        return new ActionResponse(true);
    }

    @Transactional
    public ActionResponse deleteCartItems(long userId, CartBatchDeleteRequest request) {
        requireActiveUser(userId);
        List<Long> itemIds = deduplicateIds(request.itemIds());
        if (itemIds.isEmpty()) {
            throw AppException.badRequest(ErrorCodes.CART_ITEM_NOT_FOUND, "请选择要删除的购物车条目");
        }
        List<CartItemRecord> currentItems = cartRepository.findByIds(userId, itemIds);
        if (currentItems.size() != itemIds.size()) {
            throw AppException.badRequest(ErrorCodes.CART_ITEM_NOT_FOUND, "部分购物车条目不存在");
        }
        cartRepository.deleteByIds(userId, itemIds);
        auditRepository.record(
                userId,
                "CART_BATCH_DELETE",
                "CART_ITEM",
                String.valueOf(itemIds.size()),
                safeJson(Map.of("itemIds", itemIds)),
                null,
                RequestIdHolder.get()
        );
        return new ActionResponse(true);
    }

    @Transactional
    public OrderDetailResponse createOrder(long userId, OrderCreateRequest request) {
        requireActiveUser(userId);
        closeExpiredOrders();
        String source = request.source().trim().toLowerCase();
        List<OrderItemRecord> itemSnapshots;
        List<Long> cartItemIds = List.of();
        if ("cart".equals(source)) {
            cartItemIds = deduplicateIds(request.itemIds());
            if (cartItemIds.isEmpty()) {
                throw AppException.badRequest(ErrorCodes.ORDER_ITEM_INVALID, "请至少选择一个购物车条目");
            }
            List<CartItemRecord> cartItems = cartRepository.findByIds(userId, cartItemIds);
            if (cartItems.size() != cartItemIds.size()) {
                throw AppException.badRequest(ErrorCodes.ORDER_ITEM_INVALID, "部分购物车条目不存在");
            }
            itemSnapshots = buildOrderItemsFromCart(cartItems);
        } else if ("direct".equals(source)) {
            if (request.courseId() == null || request.courseId() < 1) {
                throw AppException.badRequest(ErrorCodes.ORDER_ITEM_INVALID, "立即购买必须指定课程");
            }
            CourseOverviewRecord course = requireOrderableCourse(request.courseId());
            itemSnapshots = List.of(new OrderItemRecord(0L, 0L, course.id(), course.title(), course.priceCent(), null, null));
        } else {
            throw AppException.badRequest(ErrorCodes.ORDER_SOURCE_INVALID, "下单来源不合法");
        }
        int totalAmountCent = itemSnapshots.stream().mapToInt(OrderItemRecord::priceCent).sum();
        String orderNo = generateOrderNo(userId);
        long orderId = orderRepository.createOrder(orderNo, userId, totalAmountCent, totalAmountCent, ORDER_STATUS_PENDING, PAY_STATUS_UNPAID);
        orderRepository.createItems(orderId, itemSnapshots);
        if (!cartItemIds.isEmpty()) {
            cartRepository.deleteByIds(userId, cartItemIds);
        }
        auditRepository.record(
                userId,
                "ORDER_CREATE",
                "ORDER",
                String.valueOf(orderId),
                null,
                safeJson(Map.of(
                        "orderNo", orderNo,
                        "source", source,
                        "courseCount", itemSnapshots.size(),
                        "totalAmountCent", totalAmountCent
                )),
                RequestIdHolder.get()
        );
        userMessageService.sendOrderMessage(
                userId,
                orderId,
                "订单创建成功",
                "订单已创建，共 " + itemSnapshots.size() + " 门课程，请尽快完成支付。"
        );
        return getOrderDetail(userId, orderId);
    }

    public OrderListResponse getOrderList(long userId) {
        requireActiveUser(userId);
        closeExpiredOrders();
        List<OrderRecord> orders = orderRepository.findByUserId(userId);
        Map<Long, List<OrderItemRecord>> itemMap = orderRepository.findItemsByOrderIds(orders.stream().map(OrderRecord::id).toList())
                .stream()
                .collect(Collectors.groupingBy(OrderItemRecord::orderId, LinkedHashMap::new, Collectors.toList()));
        List<OrderSummaryResponse> list = orders.stream()
                .map(order -> toOrderSummaryResponse(
                        order,
                        itemMap.getOrDefault(order.id(), List.of()),
                        paymentRepository.findLatestByOrderNo(order.orderNo()).orElse(null),
                        refundRepository.findLatestByOrderId(order.id()).orElse(null)
                ))
                .toList();
        return new OrderListResponse(list, list.size());
    }

    public OrderDetailResponse getOrderDetail(long userId, long orderId) {
        requireActiveUser(userId);
        closeExpiredOrders();
        OrderRecord order = requireUserOrder(userId, orderId);
        List<OrderItemRecord> items = orderRepository.findItemsByOrderIds(List.of(order.id()));
        PaymentRecord payment = paymentRepository.findLatestByOrderNo(order.orderNo()).orElse(null);
        RefundApplyRecord refundApply = refundRepository.findLatestByOrderId(order.id()).orElse(null);
        return toOrderDetailResponse(order, items, payment, refundApply);
    }

    @Transactional
    public OrderDetailResponse closeOrder(long userId, long orderId) {
        requireActiveUser(userId);
        closeExpiredOrders();
        OrderRecord order = requireUserOrder(userId, orderId);
        if (order.orderStatus() != ORDER_STATUS_PENDING) {
            throw AppException.badRequest(ErrorCodes.ORDER_STATUS_INVALID, "当前订单不可关闭");
        }
        int updatedRows = orderRepository.closePendingOrder(orderId, userId);
        if (updatedRows <= 0) {
            throw AppException.badRequest(ErrorCodes.ORDER_STATUS_INVALID, "当前订单不可关闭");
        }
        auditRepository.record(
                userId,
                "ORDER_CLOSE",
                "ORDER",
                String.valueOf(orderId),
                safeJson(Map.of("orderStatus", order.orderStatus())),
                safeJson(Map.of("orderStatus", ORDER_STATUS_CLOSED)),
                RequestIdHolder.get()
        );
        userMessageService.sendOrderMessage(userId, orderId, "订单已关闭", "订单已关闭，后续不能继续支付。");
        return getOrderDetail(userId, orderId);
    }

    public com.wanyue.common.dto.OrderDtos.RefundApplySummaryResponse applyRefund(long userId, long orderId, RefundApplyRequest request) {
        requireActiveUser(userId);
        closeExpiredOrders();
        return refundService.applyRefund(userId, orderId, request);
    }

    @Transactional
    @Scheduled(
            fixedDelayString = "${wanyue.order.close-delay-ms:60000}",
            initialDelayString = "${wanyue.order.close-initial-delay-ms:60000}"
    )
    public int closeExpiredOrders() {
        return orderRepository.closeExpiredPendingOrders(LocalDateTime.now().minus(orderExpireDuration()));
    }

    private List<OrderItemRecord> buildOrderItemsFromCart(List<CartItemRecord> cartItems) {
        List<OrderItemRecord> itemSnapshots = new ArrayList<>();
        for (CartItemRecord cartItem : cartItems) {
            CourseOverviewRecord course = requireOrderableCourse(cartItem.courseId());
            itemSnapshots.add(new OrderItemRecord(0L, 0L, course.id(), course.title(), course.priceCent(), null, null));
        }
        return itemSnapshots;
    }

    private CartItemRecord requireCartItem(long userId, long itemId) {
        return cartRepository.findById(userId, itemId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.CART_ITEM_NOT_FOUND, "购物车条目不存在"));
    }

    private OrderRecord requireUserOrder(long userId, long orderId) {
        return orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_NOT_FOUND, "订单不存在"));
    }

    private CourseOverviewRecord requireOrderableCourse(long courseId) {
        CourseOverviewRecord course = courseRepository.findCourseById(courseId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.ORDER_COURSE_UNAVAILABLE, "课程不存在"));
        if (course.status() != 2) {
            throw AppException.badRequest(ErrorCodes.ORDER_COURSE_UNAVAILABLE, "仅支持购买已上架课程");
        }
        if (course.saleStatus() != 1) {
            throw AppException.badRequest(ErrorCodes.ORDER_COURSE_UNAVAILABLE, "当前课程已停售，暂不支持下单");
        }
        if (course.priceCent() <= 0 || "FREE".equalsIgnoreCase(course.payType())) {
            throw AppException.badRequest(ErrorCodes.ORDER_ITEM_INVALID, "免费课程无需下单");
        }
        return course;
    }

    private UserRecord requireActiveUser(long userId) {
        UserRecord user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.badRequest(ErrorCodes.USER_NOT_FOUND, "用户不存在"));
        if (user.status() != 1) {
            throw AppException.forbidden(ErrorCodes.USER_DISABLED, "账号已被禁用");
        }
        return user;
    }

    private CartItemResponse toCartItemResponse(CartItemRecord item) {
        return new CartItemResponse(
                item.id(),
                item.courseId(),
                item.courseTitle(),
                item.coverUrl(),
                item.teacherName(),
                item.priceCent(),
                item.courseStatus(),
                item.selected(),
                isOrderable(item),
                item.createdAt(),
                item.updatedAt()
        );
    }

    private OrderSummaryResponse toOrderSummaryResponse(OrderRecord order, List<OrderItemRecord> items, PaymentRecord payment, RefundApplyRecord refundApply) {
        LocalDateTime expireAt = order.createdAt().plus(orderExpireDuration());
        long remainingSeconds = order.orderStatus() == ORDER_STATUS_PENDING
                ? Math.max(Duration.between(LocalDateTime.now(), expireAt).getSeconds(), 0)
                : 0;
        List<OrderItemResponse> orderItems = items.stream()
                .map(item -> new OrderItemResponse(item.courseId(), item.courseTitle(), item.priceCent()))
                .toList();
        return new OrderSummaryResponse(
                order.id(),
                order.orderNo(),
                order.orderStatus(),
                order.totalAmountCent(),
                order.payAmountCent(),
                order.payStatus(),
                orderItems.size(),
                order.createdAt(),
                order.updatedAt(),
                expireAt,
                remainingSeconds,
                order.orderStatus() == ORDER_STATUS_PENDING,
                refundService.canApplyRefund(order, payment, refundApply),
                refundService.toSummary(refundApply),
                orderItems
        );
    }

    private OrderDetailResponse toOrderDetailResponse(OrderRecord order, List<OrderItemRecord> items, PaymentRecord payment, RefundApplyRecord refundApply) {
        OrderSummaryResponse summary = toOrderSummaryResponse(order, items, payment, refundApply);
        return new OrderDetailResponse(
                summary.id(),
                summary.orderNo(),
                summary.orderStatus(),
                summary.totalAmountCent(),
                summary.payAmountCent(),
                summary.payStatus(),
                summary.courseCount(),
                summary.createdAt(),
                summary.updatedAt(),
                summary.expireAt(),
                summary.remainingSeconds(),
                summary.closable(),
                summary.refundable(),
                summary.refundApply(),
                summary.items()
        );
    }

    private boolean isOrderable(CartItemRecord item) {
        return item.courseStatus() == 2 && item.priceCent() > 0;
    }

    private List<Long> deduplicateIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(new LinkedHashSet<>(ids));
    }

    private String generateOrderNo(long userId) {
        return ORDER_NO_FORMATTER.format(LocalDateTime.now())
                + String.format("%03d", Math.abs(userId % 1000))
                + ThreadLocalRandom.current().nextInt(1000, 10000);
    }

    private Duration orderExpireDuration() {
        return Duration.ofMinutes(Math.max(orderProperties.getExpireMinutes(), 1));
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
