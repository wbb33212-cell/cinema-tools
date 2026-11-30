package com.cinema.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "cinema.events";
    public static final String QUEUE = "cinema.notification.order-events";
    public static final String DLX = "cinema.events.dlx";
    public static final String DLQ = "cinema.notification.order-events.dlq";

    @Bean
    public TopicExchange cinemaEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange cinemaEventsDlx() {
        return new DirectExchange(DLX, true, false);
    }

    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(QUEUE)
                .deadLetterExchange(DLX)
                .deadLetterRoutingKey(QUEUE)
                .build();
    }

    @Bean
    public Queue notificationDlq() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    public Binding notificationBinding(Queue notificationQueue, TopicExchange cinemaEventsExchange) {
        return BindingBuilder.bind(notificationQueue).to(cinemaEventsExchange).with("order.#");
    }

    @Bean
    public Binding notificationDlqBinding(Queue notificationDlq, DirectExchange cinemaEventsDlx) {
        return BindingBuilder.bind(notificationDlq).to(cinemaEventsDlx).with(QUEUE);
    }
}
