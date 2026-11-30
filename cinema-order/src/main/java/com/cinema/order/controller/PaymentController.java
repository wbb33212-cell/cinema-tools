package com.cinema.order.controller;

import com.cinema.common.api.Result;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.order.dto.MockCallbackRequest;
import com.cinema.order.dto.PrepayResponse;
import com.cinema.order.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/{orderNo}/prepay")
    public Result<PrepayResponse> prepay(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                         @PathVariable String orderNo) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录");
        }
        return Result.ok(paymentService.prepay(userId, orderNo));
    }

    @PostMapping("/{orderNo}/refund")
    public Result<Void> refund(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                               @PathVariable String orderNo) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录");
        }
        paymentService.requestRefund(userId, orderNo);
        return Result.ok();
    }

    @PostMapping("/mock/callback")
    public Result<Void> callback(@Valid @RequestBody MockCallbackRequest request) {
        paymentService.handleCallback(request);
        return Result.ok();
    }
}
