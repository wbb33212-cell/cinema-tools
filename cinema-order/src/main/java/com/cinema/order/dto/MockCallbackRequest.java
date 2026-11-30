package com.cinema.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record MockCallbackRequest(
        @NotBlank String outTradeNo,
        @NotNull BigDecimal amount,
        @NotNull Long timestamp,
        @NotBlank String sign) {
}
