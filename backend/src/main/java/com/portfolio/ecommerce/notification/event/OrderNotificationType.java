package com.portfolio.ecommerce.notification.event;

/** Tipos de e-mail transacional disparados pelo ciclo do pedido. */
public enum OrderNotificationType {
    ORDER_PAID,
    PAYMENT_DECLINED,
    ORDER_CANCELLED
}
