package com.portfolio.ecommerce.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Invalidação do cache do catálogo quando o estoque muda por checkout/pagamento/cancelamento. */
@Configuration
public class StockEventsTopologyConfig {

    public static final String CATALOG_CACHE_EVICTION_QUEUE = "catalog.cache-eviction.q";
    public static final String CATALOG_CACHE_EVICTION_DLQ = "catalog.cache-eviction.q.dlq";

    @Bean
    public Queue catalogCacheEvictionQueue() {
        return QueueBuilder.durable(CATALOG_CACHE_EVICTION_QUEUE)
                .deadLetterExchange(RabbitTopologyConfig.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(CATALOG_CACHE_EVICTION_DLQ)
                .build();
    }

    @Bean
    public Queue catalogCacheEvictionDlq() {
        return QueueBuilder.durable(CATALOG_CACHE_EVICTION_DLQ).build();
    }

    @Bean
    public Binding stockUpdatedBinding(Queue catalogCacheEvictionQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(catalogCacheEvictionQueue).to(eventsExchange).with("stock.updated");
    }

    @Bean
    public Binding catalogCacheEvictionDlqBinding(Queue catalogCacheEvictionDlq,
                                                  DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(catalogCacheEvictionDlq).to(deadLetterExchange)
                .with(CATALOG_CACHE_EVICTION_DLQ);
    }
}
