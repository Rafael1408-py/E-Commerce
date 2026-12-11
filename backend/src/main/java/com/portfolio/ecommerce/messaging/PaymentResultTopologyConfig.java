package com.portfolio.ecommerce.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Resultado do gateway de pagamento consumido pelo módulo de pedidos. */
@Configuration
public class PaymentResultTopologyConfig {

    public static final String PAYMENT_RESULT_QUEUE = "order.payment-result.q";
    public static final String PAYMENT_RESULT_DLQ = "order.payment-result.q.dlq";

    @Bean
    public Queue paymentResultQueue() {
        return QueueBuilder.durable(PAYMENT_RESULT_QUEUE)
                .deadLetterExchange(RabbitTopologyConfig.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(PAYMENT_RESULT_DLQ)
                .build();
    }

    @Bean
    public Queue paymentResultDlq() {
        return QueueBuilder.durable(PAYMENT_RESULT_DLQ).build();
    }

    @Bean
    public Binding paymentApprovedBinding(Queue paymentResultQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(paymentResultQueue).to(eventsExchange).with("payment.approved");
    }

    @Bean
    public Binding paymentDeclinedBinding(Queue paymentResultQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(paymentResultQueue).to(eventsExchange).with("payment.declined");
    }

    @Bean
    public Binding paymentResultDlqBinding(Queue paymentResultDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(paymentResultDlq).to(deadLetterExchange).with(PAYMENT_RESULT_DLQ);
    }
}
