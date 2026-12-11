package com.portfolio.ecommerce.order.dto;

import com.portfolio.ecommerce.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Resumo para a listagem de pedidos do usuário. */
public record OrderSummaryResponse(
        UUID id,
        String orderNumber,
        OrderStatus status,
        BigDecimal total,
        int totalItems,
        Instant createdAt
) {
}
