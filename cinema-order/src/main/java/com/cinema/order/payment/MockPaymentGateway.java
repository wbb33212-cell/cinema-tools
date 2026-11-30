package com.cinema.order.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Slf4j
@Component
public class MockPaymentGateway {

    public void refund(String orderNo, String refundNo, BigDecimal amount) {
        log.info("mock refund succeeded: orderNo={}, refundNo={}, amount={}", orderNo, refundNo, amount);
    }
}
