package com.portfolio.ecommerce.payment.gateway;

/** Falha temporária do provedor: o listener deve reprocessar a mensagem. */
public class TransientPaymentException extends RuntimeException {

    public TransientPaymentException(String message) {
        super(message);
    }
}
