package com.portfolio.ecommerce.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuração do armazenamento local de imagens. */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(String localDir, String publicPath) {

    public StorageProperties {
        if (localDir == null || localDir.isBlank()) {
            localDir = "uploads";
        }
        if (publicPath == null || publicPath.isBlank()) {
            publicPath = "/uploads";
        }
        if (!publicPath.startsWith("/")) {
            publicPath = "/" + publicPath;
        }
        if (publicPath.endsWith("/")) {
            publicPath = publicPath.substring(0, publicPath.length() - 1);
        }
    }
}
