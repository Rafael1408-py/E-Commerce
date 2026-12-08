package com.portfolio.ecommerce.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class TimeConfig {

    /** Relógio injetável: permite fixar o tempo nos testes (expiração de pedidos e tokens). */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
