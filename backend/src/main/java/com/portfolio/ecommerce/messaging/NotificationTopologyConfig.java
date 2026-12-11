package com.portfolio.ecommerce.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Fila única de e-mails transacionais do ciclo do pedido. */
@Configuration
public class NotificationTopologyConfig {

    public static final String NOTIFICATION_EMAIL_QUEUE = "notification.email.q";
    public static final String NOTIFICATION_EMAIL_DLQ = "notification.email.q.dlq";

    @Bean
    public Queue notificationEmailQueue() {
        return QueueBuilder.durable(NOTIFICATION_EMAIL_QUEUE)
                .deadLetterExchange(RabbitTopologyConfig.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(NOTIFICATION_EMAIL_DLQ)
                .build();
    }

    @Bean
    public Queue notificationEmailDlq() {
        return QueueBuilder.durable(NOTIFICATION_EMAIL_DLQ).build();
    }

    @Bean
    public Binding notificationEmailBinding(Queue notificationEmailQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(notificationEmailQueue).to(eventsExchange).with("notification.*");
    }

    @Bean
    public Binding orderCancelledNotificationBinding(Queue notificationEmailQueue,
                                                     TopicExchange eventsExchange) {
        return BindingBuilder.bind(notificationEmailQueue).to(eventsExchange).with("order.cancelled");
    }

    @Bean
    public Binding notificationEmailDlqBinding(Queue notificationEmailDlq,
                                               DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(notificationEmailDlq).to(deadLetterExchange)
                .with(NOTIFICATION_EMAIL_DLQ);
    }
}
