package com.portfolio.ecommerce.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Topologia de order.created, consumida pelo processador de pagamentos. */
@Configuration
public class OrderEventsTopologyConfig {

    public static final String ORDER_CREATED_QUEUE = "payment.order-created.q";
    public static final String ORDER_CREATED_DLQ = "payment.order-created.q.dlq";

    @Bean
    public Queue orderCreatedQueue() {
        return QueueBuilder.durable(ORDER_CREATED_QUEUE)
                .deadLetterExchange(RabbitTopologyConfig.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(ORDER_CREATED_DLQ)
                .build();
    }

    @Bean
    public Queue orderCreatedDlq() {
        return QueueBuilder.durable(ORDER_CREATED_DLQ).build();
    }

    @Bean
    public Binding orderCreatedBinding(Queue orderCreatedQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(orderCreatedQueue).to(eventsExchange).with("order.created");
    }

    @Bean
    public Binding orderCreatedDlqBinding(Queue orderCreatedDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(orderCreatedDlq).to(deadLetterExchange).with(ORDER_CREATED_DLQ);
    }
}
