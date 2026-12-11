package com.portfolio.ecommerce.order.listener;

import com.portfolio.ecommerce.inventory.event.StockUpdatedEvent;
import com.portfolio.ecommerce.inventory.service.InventoryService;
import com.portfolio.ecommerce.messaging.EventEnvelopeMapper;
import com.portfolio.ecommerce.messaging.PaymentResultTopologyConfig;
import com.portfolio.ecommerce.messaging.ProcessedMessageGuard;
import com.portfolio.ecommerce.messaging.outbox.OutboxService;
import com.portfolio.ecommerce.notification.event.OrderNotificationEvent;
import com.portfolio.ecommerce.notification.event.OrderNotificationType;
import com.portfolio.ecommerce.order.entity.Order;
import com.portfolio.ecommerce.order.entity.OrderItem;
import com.portfolio.ecommerce.order.entity.OrderStatus;
import com.portfolio.ecommerce.order.repository.OrderRepository;
import com.portfolio.ecommerce.payment.entity.PaymentStatus;
import com.portfolio.ecommerce.payment.event.PaymentResultEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Aplica o resultado do pagamento ao pedido de forma idempotente e transacional:
 * aprovado confirma a baixa do estoque; recusado libera a reserva. Sempre publica um
 * stock.updated e uma notificação pelo outbox.
 */
@Component
public class OrderPaymentListener {

    private static final Logger log = LoggerFactory.getLogger(OrderPaymentListener.class);
    private static final String CONSUMER = "order-payment-listener";
    private static final int MAX_REASON_LENGTH = 255;

    private final OrderRepository orderRepository;
    private final InventoryService inventoryService;
    private final OutboxService outboxService;
    private final EventEnvelopeMapper envelopeMapper;
    private final ProcessedMessageGuard processedMessageGuard;
    private final Clock clock;

    public OrderPaymentListener(OrderRepository orderRepository,
                                InventoryService inventoryService,
                                OutboxService outboxService,
                                EventEnvelopeMapper envelopeMapper,
                                ProcessedMessageGuard processedMessageGuard,
                                Clock clock) {
        this.orderRepository = orderRepository;
        this.inventoryService = inventoryService;
        this.outboxService = outboxService;
        this.envelopeMapper = envelopeMapper;
        this.processedMessageGuard = processedMessageGuard;
        this.clock = clock;
    }

    @RabbitListener(queues = PaymentResultTopologyConfig.PAYMENT_RESULT_QUEUE)
    @Transactional
    public void onPaymentResult(Message message) {
        PaymentResultEvent event = envelopeMapper.payload(message, PaymentResultEvent.class);
        if (!processedMessageGuard.claim(envelopeMapper.messageId(message), CONSUMER)) {
            return;
        }

        Order order = orderRepository.findForUpdateById(event.orderId()).orElse(null);
        if (order == null) {
            log.warn("Resultado de pagamento ignorado: pedido {} não existe", event.orderId());
            return;
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            log.warn("Resultado de pagamento ignorado: pedido {} está {}",
                    order.getId(), order.getStatus());
            return;
        }

        Instant now = clock.instant();
        boolean approved = event.status() == PaymentStatus.APPROVED;
        if (approved) {
            order.transitionTo(OrderStatus.PAID, "Pagamento aprovado", now);
            for (OrderItem item : order.getItems()) {
                if (item.getProductId() != null) {
                    inventoryService.commit(item.getProductId(), item.getQuantity(), order.getId());
                }
            }
        } else {
            String reason = paymentFailureReason(event.failureReason());
            order.transitionTo(OrderStatus.PAYMENT_FAILED, reason, now);
            for (OrderItem item : order.getItems()) {
                if (item.getProductId() != null) {
                    inventoryService.release(item.getProductId(), item.getQuantity(), order.getId());
                }
            }
        }
        orderRepository.save(order);

        List<UUID> productIds = order.getItems().stream()
                .map(OrderItem::getProductId)
                .filter(id -> id != null)
                .toList();
        recordStockUpdated(order.getId(), productIds, approved ? "PAYMENT_APPROVED" : "PAYMENT_DECLINED", now);
        recordNotification(order, approved ? OrderNotificationType.ORDER_PAID
                : OrderNotificationType.PAYMENT_DECLINED, event.failureReason(), now);

        log.info("Pedido {} atualizado para {} após resultado do pagamento",
                order.getId(), order.getStatus());
    }

    private void recordStockUpdated(UUID orderId, List<UUID> productIds, String reason, Instant now) {
        if (productIds.isEmpty()) {
            return;
        }
        outboxService.record(
                "Order",
                orderId.toString(),
                "StockUpdated",
                "stock.updated",
                new StockUpdatedEvent(productIds, orderId, reason, now));
    }

    private void recordNotification(Order order, OrderNotificationType type,
                                    String reason, Instant now) {
        outboxService.record(
                "Order",
                order.getId().toString(),
                "NotificationRequested",
                "notification.requested",
                new OrderNotificationEvent(
                        type,
                        order.getId(),
                        order.getOrderNumber(),
                        order.getUser().getEmail(),
                        order.getUser().getName(),
                        order.getTotal(),
                        truncate(reason),
                        now));
    }

    private static String paymentFailureReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return "Pagamento recusado";
        }
        return truncate(reason);
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= MAX_REASON_LENGTH ? value : value.substring(0, MAX_REASON_LENGTH);
    }
}
