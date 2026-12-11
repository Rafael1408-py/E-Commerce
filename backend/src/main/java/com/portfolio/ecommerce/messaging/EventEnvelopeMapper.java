package com.portfolio.ecommerce.messaging;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

/** Lê o payload JSON de um evento e resolve o id usado na idempotência dos consumidores. */
@Component
public class EventEnvelopeMapper {

    private final ObjectMapper objectMapper;

    public EventEnvelopeMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public <T> T payload(Message message, Class<T> type) {
        try {
            return objectMapper.readValue(message.getBody(), type);
        } catch (Exception ex) {
            // Payload inválido não melhora com retry: vai direto para a DLQ.
            throw new AmqpRejectAndDontRequeueException("Payload de evento inválido", ex);
        }
    }

    public UUID messageId(Message message) {
        return MessageIds.from(message.getMessageProperties().getMessageId(), message.getBody());
    }
}
