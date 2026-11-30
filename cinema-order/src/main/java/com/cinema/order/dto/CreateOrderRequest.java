package com.cinema.order.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateOrderRequest(
        @NotNull Long screeningId,
        @NotEmpty @Size(max = 6, message = "单笔订单最多 6 个座位") List<Long> seatIds) {
}
