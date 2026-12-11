package com.portfolio.ecommerce.order.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Payload de order.created. Contém o necessário para o processamento de pagamento (Etapa 5)
 * sem depender de consultas ao banco no consumidor.
 */
public record OrderCreatedEvent(
        UUID orderId,
        String orderNumber,
        UUID userId,
        BigDecimal total,
        List<Item> items,
        String paymentToken,
        Instant createdAt
) {

    public record Item(
            UUID productId,
            String productName,
            int quantity,
            BigDecimal unitPrice
    ) {
    }
}
