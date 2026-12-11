package com.portfolio.ecommerce.payment.entity;

/** Resultado de uma cobrança no gateway. Falhas transitórias não geram registro. */
public enum PaymentStatus {
    APPROVED,
    DECLINED
}
