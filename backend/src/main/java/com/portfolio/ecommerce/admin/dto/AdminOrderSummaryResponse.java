package com.portfolio.ecommerce.admin.dto;

import com.portfolio.ecommerce.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Resumo de pedido para a listagem administrativa, incluindo o cliente. */
public record AdminOrderSummaryResponse(
        UUID id,
        String orderNumber,
        String customerName,
        String customerEmail,
        OrderStatus status,
        BigDecimal total,
        int totalItems,
        Instant createdAt
) {
}
