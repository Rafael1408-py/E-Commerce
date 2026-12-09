package com.portfolio.ecommerce.catalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/** DTO de entrada para criação/atualização de produto (o estoque reservado é gerido pelo módulo de inventário). */
public record ProductRequest(
        @NotBlank(message = "O SKU é obrigatório")
        @Size(max = 60, message = "O SKU deve ter no máximo 60 caracteres")
        String sku,

        @NotBlank(message = "O nome é obrigatório")
        @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres")
        String name,

        @Size(max = 4000, message = "A descrição deve ter no máximo 4000 caracteres")
        String description,

        @NotNull(message = "O preço é obrigatório")
        @DecimalMin(value = "0.00", message = "O preço não pode ser negativo")
        @Digits(integer = 10, fraction = 2, message = "O preço deve ter no máximo 2 casas decimais")
        BigDecimal price,

        @NotNull(message = "O estoque é obrigatório")
        @Min(value = 0, message = "O estoque não pode ser negativo")
        Integer stockOnHand,

        @NotNull(message = "A categoria é obrigatória")
        UUID categoryId,

        Boolean active,
        Boolean featured
) {
}
