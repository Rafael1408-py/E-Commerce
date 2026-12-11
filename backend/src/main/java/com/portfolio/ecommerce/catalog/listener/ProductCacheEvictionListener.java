package com.portfolio.ecommerce.catalog.listener;

import com.portfolio.ecommerce.config.CacheConfig;
import com.portfolio.ecommerce.inventory.event.StockUpdatedEvent;
import com.portfolio.ecommerce.messaging.EventEnvelopeMapper;
import com.portfolio.ecommerce.messaging.StockEventsTopologyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

/**
 * O detalhe do produto e os destaques expõem o estoque disponível. Quando uma reserva,
 * baixa ou devolução acontece, os caches são limpos para a próxima leitura vir do banco.
 * A limpeza é idempotente, então não precisa de processed_messages.
 */
@Component
public class ProductCacheEvictionListener {

    private static final Logger log = LoggerFactory.getLogger(ProductCacheEvictionListener.class);

    private final CacheManager cacheManager;
    private final EventEnvelopeMapper envelopeMapper;

    public ProductCacheEvictionListener(CacheManager cacheManager, EventEnvelopeMapper envelopeMapper) {
        this.cacheManager = cacheManager;
        this.envelopeMapper = envelopeMapper;
    }

    @RabbitListener(queues = StockEventsTopologyConfig.CATALOG_CACHE_EVICTION_QUEUE)
    public void onStockUpdated(Message message) {
        StockUpdatedEvent event = envelopeMapper.payload(message, StockUpdatedEvent.class);
        evict(CacheConfig.PRODUCTS);
        evict(CacheConfig.FEATURED_PRODUCTS);
        log.debug("Cache do catálogo invalidado após {} ({} produto(s), pedido {})",
                event.reason(), event.productIds().size(), event.orderId());
    }

    private void evict(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.clear();
        }
    }
}
