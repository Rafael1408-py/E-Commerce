package com.portfolio.ecommerce.cart.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Resposta agregada do carrinho. O total é o subtotal até a etapa de checkout (frete). */
public record CartResponse(
        UUID id,
        List<CartItemResponse> items,
        int totalItems,
        BigDecimal subtotal,
        BigDecimal total,
        Instant updatedAt
) {

    public static CartResponse empty() {
        return new CartResponse(null, List.of(), 0, BigDecimal.ZERO, BigDecimal.ZERO, null);
    }
}
