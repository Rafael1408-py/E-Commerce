package com.portfolio.ecommerce.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Parâmetros do relay do outbox (app.outbox.*). */
@ConfigurationProperties(prefix = "app.outbox")
public record OutboxProperties(Integer maxAttempts, Long confirmTimeoutMs) {

    public OutboxProperties {
        if (maxAttempts == null || maxAttempts < 1) {
            maxAttempts = 5;
        }
        if (confirmTimeoutMs == null || confirmTimeoutMs < 100) {
            confirmTimeoutMs = 5_000L;
        }
    }
}
