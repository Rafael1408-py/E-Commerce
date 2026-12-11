package com.portfolio.ecommerce.payment.gateway;

import com.portfolio.ecommerce.payment.entity.PaymentStatus;

/** Resposta normalizada do provedor, independente do gateway concreto. */
public record PaymentResult(
        String provider,
        String reference,
        PaymentStatus status,
        String failureReason
) {

    public boolean approved() {
        return status == PaymentStatus.APPROVED;
    }
}
