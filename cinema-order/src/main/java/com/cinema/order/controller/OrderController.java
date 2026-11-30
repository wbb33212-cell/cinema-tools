package com.cinema.order.controller;

import com.cinema.common.api.PageResult;
import com.cinema.common.api.Result;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.order.dto.CreateOrderRequest;
import com.cinema.order.dto.OrderView;
import com.cinema.order.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public Result<OrderView> create(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                    @Valid @RequestBody CreateOrderRequest request) {
        return Result.ok(orderService.create(requireUser(userId), request));
    }

    @GetMapping("/my")
    public Result<PageResult<OrderView>> my(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(orderService.listMine(requireUser(userId), status, page, size));
    }

    @GetMapping("/{orderNo}")
    public Result<OrderView> detail(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                    @PathVariable String orderNo) {
        return Result.ok(orderService.getMine(requireUser(userId), orderNo));
    }

    @PostMapping("/{orderNo}/cancel")
    public Result<Void> cancel(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                               @PathVariable String orderNo) {
        orderService.cancel(requireUser(userId), orderNo);
        return Result.ok();
    }

    private long requireUser(Long userId) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录");
        }
        return userId;
    }
}
