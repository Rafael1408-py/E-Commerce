package com.portfolio.ecommerce.catalog.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** DTO leve usado nas listagens e cards do catálogo. */
public record ProductSummaryResponse(
        UUID id,
        String sku,
        String name,
        String slug,
        BigDecimal price,
        int availableStock,
        String categoryName,
        String categorySlug,
        boolean active,
        boolean featured,
        String imageUrl
) {
}
