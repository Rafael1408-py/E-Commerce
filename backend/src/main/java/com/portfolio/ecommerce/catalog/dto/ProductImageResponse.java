package com.portfolio.ecommerce.catalog.dto;

import java.util.UUID;

/** DTO de saída de imagem de produto. */
public record ProductImageResponse(
        UUID id,
        String url,
        String altText,
        int position
) {
}
