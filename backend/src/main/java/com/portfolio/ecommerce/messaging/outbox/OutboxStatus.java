package com.portfolio.ecommerce.messaging.outbox;

/** Estado de publicação de um evento do outbox. */
public enum OutboxStatus {
    PENDING,
    PUBLISHED,
    FAILED
}
