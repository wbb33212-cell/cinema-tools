package com.cinema.order.controller;

import com.cinema.common.api.PageResult;
import com.cinema.common.api.Result;
import com.cinema.common.exception.BizException;
import com.cinema.common.exception.ErrorCode;
import com.cinema.order.dto.OrderView;
import com.cinema.order.entity.RefundRecord;
import com.cinema.order.service.OrderService;
import com.cinema.order.service.RefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService orderService;
    private final RefundService refundService;

    @GetMapping("/orders")
    public Result<PageResult<OrderView>> orders(@RequestHeader(value = "X-User-Role", required = false) String role,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        requireAdmin(role);
        return Result.ok(orderService.listForAdmin(status, page, size));
    }

    @GetMapping("/orders/{orderNo}")
    public Result<OrderView> order(@RequestHeader(value = "X-User-Role", required = false) String role,
                                   @PathVariable String orderNo) {
        requireAdmin(role);
        return Result.ok(orderService.getForAdmin(orderNo));
    }

    @PostMapping("/orders/{orderNo}/use")
    public Result<OrderView> use(@RequestHeader(value = "X-User-Role", required = false) String role,
                                 @PathVariable String orderNo) {
        requireAdmin(role);
        return Result.ok(orderService.markUsed(orderNo));
    }

    @GetMapping("/refunds")
    public Result<List<RefundRecord>> refunds(@RequestHeader(value = "X-User-Role", required = false) String role,
                                              @RequestParam(required = false) String status) {
        requireAdmin(role);
        return Result.ok(refundService.listRefunds(status));
    }

    @PostMapping("/refunds/{id}/retry")
    public Result<Void> retry(@RequestHeader(value = "X-User-Role", required = false) String role,
                              @PathVariable Long id) {
        requireAdmin(role);
        refundService.retry(id);
        return Result.ok();
    }

    private void requireAdmin(String role) {
        if (!"ADMIN".equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN, "需要管理员权限");
        }
    }
}
