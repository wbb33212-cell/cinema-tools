package com.cinema.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderView(
        Long id,
        String orderNo,
        Long userId,
        Long screeningId,
        String movieTitle,
        String hallName,
        LocalDateTime startTime,
        Integer seatCount,
        BigDecimal totalAmount,
        String status,
        String closeReason,
        LocalDateTime expireAt,
        LocalDateTime paidAt,
        LocalDateTime createdAt,
        List<OrderItemView> items) {
}
