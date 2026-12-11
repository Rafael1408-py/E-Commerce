package com.portfolio.ecommerce.inventory.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Estoque de um ou mais produtos mudou. O catálogo escuta este evento para invalidar o cache
 * de detalhe e de destaques, que expõem o estoque disponível.
 */
public record StockUpdatedEvent(
        List<UUID> productIds,
        UUID orderId,
        String reason,
        Instant occurredAt
) {
}
