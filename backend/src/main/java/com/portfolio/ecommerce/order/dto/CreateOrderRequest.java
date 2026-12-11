package com.portfolio.ecommerce.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

/** Entrada do checkout; o restante (preços, estoque, frete) é sempre calculado no servidor. */
public record CreateOrderRequest(
        @NotNull(message = "O endereço de entrega é obrigatório")
        UUID addressId,

        @NotBlank(message = "O token de pagamento é obrigatório")
        @Pattern(regexp = "sim_approve|sim_decline|sim_error",
                message = "Token de pagamento inválido")
        String paymentToken
) {
}
