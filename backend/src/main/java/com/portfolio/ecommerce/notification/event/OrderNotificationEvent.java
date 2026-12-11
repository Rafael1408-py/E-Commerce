package com.portfolio.ecommerce.notification.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Evento de notificação transacional, consumido pelo listener de e-mail. */
public record OrderNotificationEvent(
        OrderNotificationType type,
        UUID orderId,
        String orderNumber,
        String recipientEmail,
        String customerName,
        BigDecimal total,
        String reason,
        Instant occurredAt
) {
}
