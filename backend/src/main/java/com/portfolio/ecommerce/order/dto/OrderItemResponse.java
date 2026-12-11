package com.portfolio.ecommerce.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Item do pedido com os dados do produto no momento da compra. */
public record OrderItemResponse(
        UUID productId,
        String productName,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal
) {
}
