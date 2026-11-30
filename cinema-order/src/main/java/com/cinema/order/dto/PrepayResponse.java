package com.cinema.order.dto;

import java.math.BigDecimal;

public record PrepayResponse(
        String outTradeNo,
        BigDecimal amount,
        long timestamp,
        String sign) {
}
