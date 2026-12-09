package com.portfolio.ecommerce.catalog.dto;

import java.util.UUID;

/** DTO de saída de categoria. */
public record CategoryResponse(
        UUID id,
        String name,
        String slug,
        String description,
        boolean active
) {
}
