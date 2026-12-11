package com.portfolio.ecommerce.payment.gateway;

/**
 * Porta do provedor de pagamento. Trocar o gateway simulado por Stripe/Mercado Pago
 * significa fornecer outra implementação deste contrato, sem tocar no domínio do pedido.
 */
public interface PaymentGateway {

    PaymentResult charge(PaymentRequest request);
}
