package com.portfolio.ecommerce.admin.dto;

import java.math.BigDecimal;

/** Produto mais vendido no período, a partir do snapshot dos itens de pedidos pagos. */
public record TopProductResponse(
        String productName,
        long quantity,
        BigDecimal revenue
) {
}
