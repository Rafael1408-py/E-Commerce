package com.portfolio.ecommerce.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * Habilita o Spring Cache. O tipo (Redis), o TTL padrão e o prefixo das chaves vêm do application.yml.
 * TTLs específicos por cache e a serialização dos valores serão definidos na Etapa 2,
 * junto com os primeiros dados que de fato entram em cache.
 */
@Configuration
@EnableCaching
public class CacheConfig {
}
