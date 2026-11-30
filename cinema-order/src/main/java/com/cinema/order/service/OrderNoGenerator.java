package com.cinema.order.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public final class OrderNoGenerator {

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyMMddHHmmss");

    private OrderNoGenerator() {
    }

    public static String orderNo() {
        return next("C");
    }

    public static String outTradeNo() {
        return next("M");
    }

    public static String refundNo() {
        return next("R");
    }

    private static String next(String prefix) {
        return prefix + TIMESTAMP.format(LocalDateTime.now())
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
