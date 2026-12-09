package com.portfolio.ecommerce.catalog.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** DTO de saída completo de um produto. */
public record ProductResponse(
        UUID id,
        String sku,
        String name,
        String slug,
        String description,
        BigDecimal price,
        int stockOnHand,
        int stockReserved,
        int availableStock,
        CategoryResponse category,
        boolean active,
        boolean featured,
        List<ProductImageResponse> images
) {
}
