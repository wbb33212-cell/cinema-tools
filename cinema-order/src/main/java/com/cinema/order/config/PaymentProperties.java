package com.cinema.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.payment")
public record PaymentProperties(String mockSecret, int callbackWindowSeconds) {
}
