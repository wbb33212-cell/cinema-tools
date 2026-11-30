package com.cinema.order.client;

import java.math.BigDecimal;

public record MovieSeat(
        Long seatId,
        Integer rowNo,
        Integer colNo,
        String seatType,
        BigDecimal price) {
}
