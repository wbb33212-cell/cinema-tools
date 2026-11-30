package com.cinema.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.order")
public record OrderProperties(int expireMinutes, int seatLockTtlMinutes, int maxSeatsPerOrder) {
}
