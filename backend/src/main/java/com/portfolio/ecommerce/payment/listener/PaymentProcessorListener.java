package com.portfolio.ecommerce.payment.listener;

import com.portfolio.ecommerce.messaging.EventEnvelopeMapper;
import com.portfolio.ecommerce.messaging.OrderEventsTopologyConfig;
import com.portfolio.ecommerce.messaging.ProcessedMessageGuard;
import com.portfolio.ecommerce.messaging.outbox.OutboxService;
import com.portfolio.ecommerce.order.entity.Order;
import com.portfolio.ecommerce.order.entity.OrderStatus;
import com.portfolio.ecommerce.order.event.OrderCreatedEvent;
import com.portfolio.ecommerce.order.repository.OrderRepository;
import com.portfolio.ecommerce.payment.entity.Payment;
import com.portfolio.ecommerce.payment.event.PaymentResultEvent;
import com.portfolio.ecommerce.payment.gateway.PaymentGateway;
import com.portfolio.ecommerce.payment.gateway.PaymentRequest;
import com.portfolio.ecommerce.payment.gateway.PaymentResult;
import com.portfolio.ecommerce.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Consome order.created e chama o gateway. A chamada e a gravação do resultado + evento de
 * saída acontecem na mesma transação: se o gateway falhar de forma transitória, o claim de
 * idempotência também volta atrás e a mensagem é reprocessada.
 */
@Component
public class PaymentProcessorListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentProcessorListener.class);
    private static final String CONSUMER = "payment-processor";

    private final PaymentGateway paymentGateway;
    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final OutboxService outboxService;
    private final EventEnvelopeMapper envelopeMapper;
    private final ProcessedMessageGuard processedMessageGuard;
    private final Clock clock;

    public PaymentProcessorListener(PaymentGateway paymentGateway,
                                    PaymentRepository paymentRepository,
                                    OrderRepository orderRepository,
                                    OutboxService outboxService,
                                    EventEnvelopeMapper envelopeMapper,
                                    ProcessedMessageGuard processedMessageGuard,
                                    Clock clock) {
        this.paymentGateway = paymentGateway;
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.outboxService = outboxService;
        this.envelopeMapper = envelopeMapper;
        this.processedMessageGuard = processedMessageGuard;
        this.clock = clock;
    }

    @RabbitListener(queues = OrderEventsTopologyConfig.ORDER_CREATED_QUEUE)
    @Transactional
    public void process(Message message) {
        OrderCreatedEvent event = envelopeMapper.payload(message, OrderCreatedEvent.class);
        if (!processedMessageGuard.claim(envelopeMapper.messageId(message), CONSUMER)) {
            return;
        }

        // Proteção extra caso o mesmo pedido gere outro order.created (ex.: republicação manual).
        if (paymentRepository.existsByOrderId(event.orderId())) {
            log.debug("Pedido {} já possui pagamento registrado", event.orderId());
            return;
        }

        Order order = orderRepository.findById(event.orderId()).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            log.warn("order.created ignorado: pedido {} não está aguardando pagamento",
                    event.orderId());
            return;
        }

        // Eventos publicados antes da Etapa 5 não carregam token; não há como cobrá-los.
        if (event.paymentToken() == null || event.paymentToken().isBlank()) {
            log.warn("order.created sem token de pagamento ignorado: pedido {}", event.orderId());
            return;
        }

        PaymentResult result = paymentGateway.charge(new PaymentRequest(
                event.orderId(), event.orderNumber(), event.total(), event.paymentToken()));

        Instant now = clock.instant();
        Payment payment = paymentRepository.save(new Payment(
                null,
                event.orderId(),
                result.provider(),
                result.reference(),
                result.status(),
                event.total(),
                result.failureReason(),
                now));

        boolean approved = result.approved();
        outboxService.record(
                "Payment",
                payment.getId().toString(),
                approved ? "PaymentApproved" : "PaymentDeclined",
                approved ? "payment.approved" : "payment.declined",
                new PaymentResultEvent(
                        event.orderId(),
                        payment.getId(),
                        event.total(),
                        result.status(),
                        result.failureReason(),
                        now));

        log.info("Pagamento {} do pedido {}: {}",
                payment.getId(), event.orderId(), result.status());
    }
}
