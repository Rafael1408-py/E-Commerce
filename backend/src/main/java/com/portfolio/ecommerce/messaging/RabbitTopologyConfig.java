package com.portfolio.ecommerce.messaging;

import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exchanges compartilhadas por todos os módulos. As filas, bindings e dead-letter queues
 * são declaradas junto com cada consumidor (Etapas 4 e 5), para não existirem filas sem uso.
 */
@Configuration
public class RabbitTopologyConfig {

    /** Exchange de eventos de domínio (order.created, payment.approved, ...). */
    public static final String EVENTS_EXCHANGE = "ecommerce.events";

    /** Exchange que recebe as mensagens rejeitadas após esgotar as tentativas. */
    public static final String DEAD_LETTER_EXCHANGE = "ecommerce.dlx";

    @Bean
    public TopicExchange eventsExchange() {
        return ExchangeBuilder.topicExchange(EVENTS_EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(DEAD_LETTER_EXCHANGE).durable(true).build();
    }
}
