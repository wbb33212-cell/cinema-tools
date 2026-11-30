package com.cinema.movie.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ScreeningRequest(
        @NotNull Long movieId,
        @NotNull Long hallId,
        @NotNull LocalDateTime startTime,
        @NotNull @DecimalMin("0.01") BigDecimal basePrice) {
}
