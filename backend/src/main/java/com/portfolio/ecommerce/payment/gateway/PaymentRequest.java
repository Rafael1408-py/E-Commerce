package com.portfolio.ecommerce.payment.gateway;

import java.math.BigDecimal;
import java.util.UUID;

/** Dados mínimos enviados ao provedor. Nenhum dado de cartão trafega pela aplicação. */
public record PaymentRequest(
        UUID orderId,
        String orderNumber,
        BigDecimal amount,
        String token
) {
}
