package com.cinema.order.dto;

import java.math.BigDecimal;

public record SeatView(
        Long seatId,
        Integer rowNo,
        Integer colNo,
        String seatType,
        BigDecimal price,
        String status) {
}
