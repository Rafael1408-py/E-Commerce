package com.portfolio.ecommerce.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Parâmetros do ciclo de pedidos (app.orders.*). */
@ConfigurationProperties(prefix = "app.orders")
public record OrderProperties(Integer expirationMinutes) {

    public OrderProperties {
        if (expirationMinutes == null || expirationMinutes < 1) {
            expirationMinutes = 30;
        }
    }
}
