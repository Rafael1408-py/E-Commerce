package com.portfolio.ecommerce.catalog.dto;

import java.math.BigDecimal;

/**
 * Filtros do catálogo. {@code active} nulo significa "todos" (uso administrativo);
 * o catálogo público sempre consulta com {@code active = true}.
 */
public record ProductSearchCriteria(
        String q,
        String categorySlug,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Boolean featured,
        Boolean active
) {
}
