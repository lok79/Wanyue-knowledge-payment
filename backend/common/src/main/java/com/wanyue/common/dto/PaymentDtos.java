package com.wanyue.common.dto;

import com.wanyue.common.dto.OrderDtos.OrderItemResponse;
import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.Map;

public final class PaymentDtos {
    private PaymentDtos() {
    }

    public record PrepayRequest(
            @NotBlank String orderNo,
            String channel
    ) {
    }

    public record WechatPrepayResponse(
            String channel,
            String payNo,
            int amountCent,
            Map<String, String> payParams
    ) {
    }

    public record AlipayPrepayResponse(
            String channel,
            String payNo,
            int amountCent,
            String payUrl,
            String payForm
    ) {
    }

    public record PayOrderStatusResponse(
            String orderNo,
            int orderStatus,
            int payStatus,
            String statusMessage,
            Integer channel,
            int payAmountCent,
            String payNo,
            String thirdTradeNo,
            boolean accessGranted,
            List<OrderItemResponse> items
    ) {
    }

    public record CallbackResponse(
            String code,
            String message
    ) {
    }
}
