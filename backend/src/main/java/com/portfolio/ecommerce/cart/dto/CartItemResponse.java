package com.portfolio.ecommerce.cart.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Item do carrinho com preço e disponibilidade recalculados a partir do produto atual. */
public record CartItemResponse(
        UUID id,
        UUID productId,
        String productName,
        String productSlug,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal,
        int availableStock,
        boolean active,
        boolean available
) {
}
