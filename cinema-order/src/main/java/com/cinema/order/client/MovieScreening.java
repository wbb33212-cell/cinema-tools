package com.cinema.order.client;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MovieScreening(
        Long id,
        Long movieId,
        String movieTitle,
        String posterUrl,
        Integer durationMin,
        Long hallId,
        String hallName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        BigDecimal basePrice,
        String status,
        Integer seatCount) {
}
