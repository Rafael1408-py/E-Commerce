package com.portfolio.ecommerce.order.dto;

import com.portfolio.ecommerce.order.entity.OrderStatus;

import java.time.Instant;

/** Uma transição de status registrada no histórico do pedido. */
public record OrderStatusHistoryResponse(
        OrderStatus fromStatus,
        OrderStatus toStatus,
        String reason,
        Instant changedAt
) {
}
