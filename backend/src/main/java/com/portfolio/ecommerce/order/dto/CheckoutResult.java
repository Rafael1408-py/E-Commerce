package com.portfolio.ecommerce.order.dto;

/** Resultado do checkout: o pedido e se ele acabou de ser criado ou é replay idempotente. */
public record CheckoutResult(OrderResponse order, boolean created) {
}
