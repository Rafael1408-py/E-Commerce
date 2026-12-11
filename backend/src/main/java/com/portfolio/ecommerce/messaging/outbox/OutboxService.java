package com.portfolio.ecommerce.messaging.outbox;

import com.portfolio.ecommerce.config.OutboxProperties;
import com.portfolio.ecommerce.messaging.RabbitTopologyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Outbox transacional. {@link #record} deve ser chamado dentro da transação do agregado;
 * {@link #publishPending} roda em uma transação própria, com lock SKIP LOCKED e publisher confirms.
 */
@Service
public class OutboxService {

    private static final Logger log = LoggerFactory.getLogger(OutboxService.class);
    private static final int BATCH_SIZE = 100;

    private final OutboxEventRepository outboxEventRepository;
    private final OutboxProperties properties;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OutboxService(OutboxEventRepository outboxEventRepository,
                         OutboxProperties properties,
                         RabbitTemplate rabbitTemplate,
                         ObjectMapper objectMapper,
                         Clock clock) {
        this.outboxEventRepository = outboxEventRepository;
        this.properties = properties;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /** Grava o evento na mesma transação do agregado que o originou. */
    public void record(String aggregateType, String aggregateId, String eventType,
                       String routingKey, Object payload) {
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao serializar o evento " + eventType, ex);
        }
        outboxEventRepository.save(new OutboxEvent(
                null,
                aggregateType,
                aggregateId,
                eventType,
                routingKey,
                json,
                OutboxStatus.PENDING,
                0,
                null,
                clock.instant(),
                null));
    }

    /** Publica até {@value #BATCH_SIZE} eventos pendentes; devolve quantos foram confirmados. */
    @Transactional
    public int publishPending() {
        List<OutboxEvent> events = outboxEventRepository.lockPending(BATCH_SIZE);
        int published = 0;
        for (OutboxEvent event : events) {
            try {
                publish(event);
                event.markPublished(clock.instant());
                published++;
            } catch (Exception ex) {
                log.warn("Falha ao publicar evento {} ({}): {}",
                        event.getId(), event.getEventType(), ex.getMessage());
                event.recordFailure(ex.getMessage(), properties.maxAttempts());
            }
        }
        return published;
    }

    private void publish(OutboxEvent event) throws Exception {
        MessageProperties messageProperties = new MessageProperties();
        messageProperties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        messageProperties.setContentEncoding(StandardCharsets.UTF_8.name());
        messageProperties.setMessageId(event.getId().toString());
        messageProperties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        messageProperties.setHeader("eventType", event.getEventType());

        Message message = new Message(event.getPayload().getBytes(StandardCharsets.UTF_8), messageProperties);
        CorrelationData correlation = new CorrelationData(event.getId().toString());

        rabbitTemplate.send(RabbitTopologyConfig.EVENTS_EXCHANGE, event.getRoutingKey(), message, correlation);

        CorrelationData.Confirm confirm = correlation.getFuture()
                .get(properties.confirmTimeoutMs(), TimeUnit.MILLISECONDS);
        if (confirm == null || !confirm.isAck()) {
            String reason = confirm == null ? "confirmação de publicação não recebida" : confirm.getReason();
            throw new IllegalStateException(reason == null ? "publicação rejeitada pelo broker" : reason);
        }
    }
}
