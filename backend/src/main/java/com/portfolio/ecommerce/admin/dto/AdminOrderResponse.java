package com.portfolio.ecommerce.admin.dto;

import com.portfolio.ecommerce.order.dto.OrderResponse;

/** Detalhe administrativo do pedido: dados do cliente + pedido completo. */
public record AdminOrderResponse(
        String customerName,
        String customerEmail,
        OrderResponse order
) {
}
