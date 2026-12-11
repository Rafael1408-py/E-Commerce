package com.portfolio.ecommerce.messaging;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Garante entrega effectively-once por consumidor: a PK (message_id, consumer) só é inserida
 * uma vez. A inserção participa da transação do listener, então um rollback também libera a
 * mensagem para nova tentativa.
 */
@Component
public class ProcessedMessageGuard {

    private final JdbcTemplate jdbcTemplate;

    public ProcessedMessageGuard(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean claim(UUID messageId, String consumer) {
        int inserted = jdbcTemplate.update("""
                INSERT INTO processed_messages (message_id, consumer)
                VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, messageId, consumer);
        return inserted > 0;
    }
}
