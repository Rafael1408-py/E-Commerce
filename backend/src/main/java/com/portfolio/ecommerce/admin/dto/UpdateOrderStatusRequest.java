package com.portfolio.ecommerce.admin.dto;

import com.portfolio.ecommerce.order.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Mudança administrativa de status do pedido (envio, entrega ou cancelamento). */
public record UpdateOrderStatusRequest(
        @NotNull(message = "O status é obrigatório")
        OrderStatus status,

        @Size(max = 255, message = "O motivo deve ter no máximo 255 caracteres")
        String reason
) {
}
