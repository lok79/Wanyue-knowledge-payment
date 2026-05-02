package com.wanyue.order.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.OrderDtos.OrderCreateRequest;
import com.wanyue.common.dto.OrderDtos.OrderDetailResponse;
import com.wanyue.common.dto.OrderDtos.OrderListResponse;
import com.wanyue.common.dto.OrderDtos.RefundApplyRequest;
import com.wanyue.common.dto.OrderDtos.RefundApplySummaryResponse;
import com.wanyue.common.service.TradeOrderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/order/v1")
public class OrderController {
    private final TradeOrderService tradeOrderService;

    public OrderController(TradeOrderService tradeOrderService) {
        this.tradeOrderService = tradeOrderService;
    }

    @PostMapping("/create")
    public ApiResponse<OrderDetailResponse> create(@Valid @RequestBody OrderCreateRequest request) {
        return ApiResponse.ok(tradeOrderService.createOrder(AuthContext.currentUserId(), request));
    }

    @GetMapping("/list")
    public ApiResponse<OrderListResponse> list() {
        return ApiResponse.ok(tradeOrderService.getOrderList(AuthContext.currentUserId()));
    }

    @GetMapping("/{orderId}")
    public ApiResponse<OrderDetailResponse> detail(@PathVariable long orderId) {
        return ApiResponse.ok(tradeOrderService.getOrderDetail(AuthContext.currentUserId(), orderId));
    }

    @PostMapping("/{orderId}/close")
    public ApiResponse<OrderDetailResponse> close(@PathVariable long orderId) {
        return ApiResponse.ok(tradeOrderService.closeOrder(AuthContext.currentUserId(), orderId));
    }

    @PostMapping("/{orderId}/refund/apply")
    public ApiResponse<RefundApplySummaryResponse> applyRefund(@PathVariable long orderId, @Valid @RequestBody RefundApplyRequest request) {
        return ApiResponse.ok(tradeOrderService.applyRefund(AuthContext.currentUserId(), orderId, request));
    }
}
