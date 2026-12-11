package com.portfolio.ecommerce.order.entity;

/** Ciclo de vida do pedido. As transições válidas ficam concentradas aqui (padrão State). */
public enum OrderStatus {

    PENDING_PAYMENT,
    PAID,
    SHIPPED,
    DELIVERED,
    PAYMENT_FAILED,
    CANCELLED;

    public boolean canTransitionTo(OrderStatus target) {
        return switch (this) {
            case PENDING_PAYMENT -> target == PAID || target == PAYMENT_FAILED || target == CANCELLED;
            case PAID -> target == SHIPPED || target == CANCELLED;
            case SHIPPED -> target == DELIVERED;
            case DELIVERED, PAYMENT_FAILED, CANCELLED -> false;
        };
    }

    /** Cliente pode cancelar enquanto o pedido ainda não foi enviado. */
    public boolean isCancellable() {
        return this == PENDING_PAYMENT || this == PAID;
    }
}
