package com.cinema.order.service;

import com.cinema.order.config.OutboxProperties;
import com.cinema.order.entity.OutboxEvent;
import com.cinema.order.mapper.OutboxEventMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventMapper outboxEventMapper;
    private final ObjectMapper objectMapper;
    private final OutboxProperties outboxProperties;

    public void publish(String routingKey, String type, Map<String, Object> data) {
        String eventId = UUID.randomUUID().toString();
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("type", type);
        envelope.put("occurredAt", LocalDateTime.now().toString());
        envelope.put("data", data);

        OutboxEvent event = new OutboxEvent();
        event.setEventId(eventId);
        event.setTopic(outboxProperties.exchange());
        event.setRoutingKey(routingKey);
        event.setPayload(toJson(envelope));
        event.setStatus("NEW");
        event.setRetryCount(0);
        event.setNextRetryAt(LocalDateTime.now());
        outboxEventMapper.insert(event);
    }

    private String toJson(Map<String, Object> envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("serialize outbox event failed", e);
        }
    }
}
