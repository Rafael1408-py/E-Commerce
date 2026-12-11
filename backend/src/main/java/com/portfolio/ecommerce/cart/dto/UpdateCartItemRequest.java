package com.portfolio.ecommerce.cart.dto;

import jakarta.validation.constraints.Min;

/** DTO para alterar a quantidade de um item do carrinho. */
public record UpdateCartItemRequest(
        @Min(value = 1, message = "A quantidade deve ser pelo menos 1")
        int quantity
) {
}
