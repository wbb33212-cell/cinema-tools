package com.cinema.order.task;

import com.cinema.order.entity.Order;
import com.cinema.order.mapper.OrderMapper;
import com.cinema.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderCloseTask {

    private final OrderMapper orderMapper;
    private final OrderService orderService;

    @Scheduled(fixedDelay = 15000)
    public void closeExpired() {
        List<Order> expired = orderMapper.selectExpired(100);
        for (Order order : expired) {
            try {
                boolean closed = orderService.closeIfPending(order.getOrderNo(), "TIMEOUT");
                if (closed) {
                    log.info("closed expired order {}", order.getOrderNo());
                }
            } catch (Exception e) {
                log.warn("close expired order failed: {}", order.getOrderNo(), e);
            }
        }
    }
}
