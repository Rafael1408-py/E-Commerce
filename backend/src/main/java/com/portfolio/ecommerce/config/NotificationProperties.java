package com.portfolio.ecommerce.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Parâmetros de envio de e-mail (app.notifications.*). */
@ConfigurationProperties(prefix = "app.notifications")
public record NotificationProperties(Boolean enabled, String from) {

    public NotificationProperties {
        if (enabled == null) {
            enabled = true;
        }
        if (from == null || from.isBlank()) {
            from = "no-reply@ecommerce.local";
        }
    }
}
