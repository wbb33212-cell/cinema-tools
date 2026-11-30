package com.cinema.movie.dto;

import java.math.BigDecimal;

public record ScreeningSeatView(
        Long seatId,
        Integer rowNo,
        Integer colNo,
        String seatType,
        BigDecimal price) {
}
