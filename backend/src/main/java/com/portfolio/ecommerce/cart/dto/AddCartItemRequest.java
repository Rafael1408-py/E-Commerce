package com.portfolio.ecommerce.cart.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** DTO para adicionar um produto ao carrinho. */
public record AddCartItemRequest(
        @NotNull(message = "O produto é obrigatório")
        UUID productId,

        @Min(value = 1, message = "A quantidade deve ser pelo menos 1")
        int quantity
) {
}
