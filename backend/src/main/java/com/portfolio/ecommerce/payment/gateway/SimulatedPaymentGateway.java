package com.portfolio.ecommerce.payment.gateway;

import com.portfolio.ecommerce.payment.entity.PaymentStatus;
import org.springframework.stereotype.Component;

/**
 * Gateway simulado para demonstrar o fluxo assíncrono sem dados reais de cartão.
 * O frontend envia apenas um token de teste que determina o comportamento:
 * sim_approve (aprovado), sim_decline (recusado) e sim_error (falha transitória).
 */
@Component
public class SimulatedPaymentGateway implements PaymentGateway {

    public static final String APPROVE_TOKEN = "sim_approve";
    public static final String DECLINE_TOKEN = "sim_decline";
    public static final String ERROR_TOKEN = "sim_error";

    private static final String PROVIDER = "SIMULATED";

    @Override
    public PaymentResult charge(PaymentRequest request) {
        String reference = "SIM-" + request.orderId();
        return switch (request.token()) {
            case APPROVE_TOKEN -> new PaymentResult(
                    PROVIDER, reference, PaymentStatus.APPROVED, null);
            case DECLINE_TOKEN -> new PaymentResult(
                    PROVIDER, reference, PaymentStatus.DECLINED,
                    "Pagamento recusado pelo emissor (simulado)");
            case ERROR_TOKEN -> throw new TransientPaymentException(
                    "Falha temporária simulada no gateway de pagamento");
            default -> throw new IllegalArgumentException(
                    "Token de pagamento desconhecido: " + request.token());
        };
    }
}
