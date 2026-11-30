package com.cinema.order.dto;

import java.math.BigDecimal;

public record OrderItemView(
        Long seatId,
        Integer rowNo,
        Integer colNo,
        String seatType,
        BigDecimal unitPrice) {
}
