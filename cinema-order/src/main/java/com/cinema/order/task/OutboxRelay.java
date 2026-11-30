package com.cinema.order.task;

import com.cinema.order.config.OutboxProperties;
import com.cinema.order.entity.OutboxEvent;
import com.cinema.order.mapper.OutboxEventMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelay {

    private final OutboxEventMapper outboxEventMapper;
    private final RabbitTemplate rabbitTemplate;
    private final OutboxProperties outboxProperties;

    @Scheduled(fixedDelay = 3000)
    public void relay() {
        List<OutboxEvent> events = outboxEventMapper.selectDue(10, 50);
        for (OutboxEvent event : events) {
            try {
                rabbitTemplate.convertAndSend(outboxProperties.exchange(), event.getRoutingKey(), event.getPayload(),
                        message -> {
                            message.getMessageProperties().setMessageId(event.getEventId());
                            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                            message.getMessageProperties().setContentType("application/json");
                            return message;
                        });
                outboxEventMapper.markSent(event.getId());
            } catch (Exception e) {
                int retries = event.getRetryCount() == null ? 0 : event.getRetryCount();
                long delay = Math.min(300, 5L << Math.min(retries, 6));
                outboxEventMapper.markFailed(event.getId(), LocalDateTime.now().plusSeconds(delay));
                log.warn("outbox send failed, eventId={}, retry={}", event.getEventId(), retries, e);
            }
        }
    }
}
