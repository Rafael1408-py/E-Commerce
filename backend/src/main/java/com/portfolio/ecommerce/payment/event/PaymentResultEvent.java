package com.portfolio.ecommerce.payment.event;

import com.portfolio.ecommerce.payment.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Resultado da cobrança publicado para o módulo de pedidos confirmar ou liberar o estoque. */
public record PaymentResultEvent(
        UUID orderId,
        UUID paymentId,
        BigDecimal amount,
        PaymentStatus status,
        String failureReason,
        Instant occurredAt
) {
}
