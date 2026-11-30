package com.cinema.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SeatMapView(
        Long screeningId,
        String movieTitle,
        String hallName,
        LocalDateTime startTime,
        BigDecimal basePrice,
        Integer rowCount,
        Integer colCount,
        List<SeatView> seats) {
}
