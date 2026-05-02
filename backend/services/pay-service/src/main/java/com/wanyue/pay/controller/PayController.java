package com.wanyue.pay.controller;

import com.wanyue.common.api.ApiResponse;
import com.wanyue.common.auth.AuthContext;
import com.wanyue.common.dto.PaymentDtos.AlipayPrepayResponse;
import com.wanyue.common.dto.PaymentDtos.CallbackResponse;
import com.wanyue.common.dto.PaymentDtos.PayOrderStatusResponse;
import com.wanyue.common.dto.PaymentDtos.PrepayRequest;
import com.wanyue.common.dto.PaymentDtos.WechatPrepayResponse;
import com.wanyue.common.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/pay/v1")
public class PayController {
    private final PaymentService paymentService;

    public PayController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/prepay")
    public ApiResponse<WechatPrepayResponse> prepay(@Valid @RequestBody PrepayRequest request) {
        return ApiResponse.ok(paymentService.createWechatPrepay(AuthContext.currentUserId(), request));
    }

    @PostMapping("/prepay/alipay")
    public ApiResponse<AlipayPrepayResponse> alipayPrepay(@Valid @RequestBody PrepayRequest request) {
        return ApiResponse.ok(paymentService.createAlipayPrepay(AuthContext.currentUserId(), request));
    }

    @PostMapping("/callback/wechat")
    public CallbackResponse wechatCallback(@RequestHeader HttpHeaders headers, @RequestBody String body) {
        paymentService.handleWechatCallback(headers, body);
        return new CallbackResponse("SUCCESS", "成功");
    }

    @GetMapping("/order/{orderNo}/status")
    public ApiResponse<PayOrderStatusResponse> orderStatus(@PathVariable String orderNo) {
        return ApiResponse.ok(paymentService.getOrderStatus(AuthContext.currentUserId(), orderNo));
    }

    @PostMapping("/order/{orderNo}/reconcile/alipay")
    public ApiResponse<PayOrderStatusResponse> reconcileAlipay(@PathVariable String orderNo) {
        return ApiResponse.ok(paymentService.reconcileAlipayOrder(AuthContext.currentUserId(), orderNo));
    }

    @PostMapping("/order/{orderNo}/reconcile/wechat")
    public ApiResponse<PayOrderStatusResponse> reconcileWechat(@PathVariable String orderNo) {
        return ApiResponse.ok(paymentService.reconcileWechatOrder(AuthContext.currentUserId(), orderNo));
    }

    @PostMapping("/callback/alipay")
    public String alipayCallback(@RequestParam Map<String, String> params) {
        paymentService.handleAlipayCallback(params);
        return "success";
    }
}
