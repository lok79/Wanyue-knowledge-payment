package com.wanyue.order.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.OrderDtos.ActionResponse;
import com.wanyue.common.dto.OrderDtos.CartAddRequest;
import com.wanyue.common.dto.OrderDtos.CartBatchDeleteRequest;
import com.wanyue.common.dto.OrderDtos.CartItemResponse;
import com.wanyue.common.dto.OrderDtos.CartListResponse;
import com.wanyue.common.dto.OrderDtos.CartUpdateRequest;
import com.wanyue.common.service.TradeOrderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart/v1")
public class CartController {
    private final TradeOrderService tradeOrderService;

    public CartController(TradeOrderService tradeOrderService) {
        this.tradeOrderService = tradeOrderService;
    }

    @PostMapping("/items")
    public ApiResponse<CartItemResponse> addItem(@Valid @RequestBody CartAddRequest request) {
        return ApiResponse.ok(tradeOrderService.addCartItem(AuthContext.currentUserId(), request));
    }

    @GetMapping("/items")
    public ApiResponse<CartListResponse> listItems() {
        return ApiResponse.ok(tradeOrderService.getCartItems(AuthContext.currentUserId()));
    }

    @PutMapping("/items/{id}")
    public ApiResponse<CartItemResponse> updateItem(@PathVariable long id, @Valid @RequestBody CartUpdateRequest request) {
        return ApiResponse.ok(tradeOrderService.updateCartItem(AuthContext.currentUserId(), id, request));
    }

    @DeleteMapping("/items/{id}")
    public ApiResponse<ActionResponse> deleteItem(@PathVariable long id) {
        return ApiResponse.ok(tradeOrderService.deleteCartItem(AuthContext.currentUserId(), id));
    }

    @DeleteMapping("/items")
    public ApiResponse<ActionResponse> deleteItems(@Valid @RequestBody CartBatchDeleteRequest request) {
        return ApiResponse.ok(tradeOrderService.deleteCartItems(AuthContext.currentUserId(), request));
    }
}
