package com.cinema.notification.listener;

import com.cinema.notification.config.RabbitConfig;
import com.cinema.notification.service.NotificationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventListener {

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.QUEUE, ackMode = "MANUAL")
    public void onMessage(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        String messageId = message.getMessageProperties().getMessageId();
        try {
            JsonNode envelope = objectMapper.readTree(message.getBody());
            notificationService.handle(envelope);
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("consume order event failed, messageId={}", messageId, e);
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
