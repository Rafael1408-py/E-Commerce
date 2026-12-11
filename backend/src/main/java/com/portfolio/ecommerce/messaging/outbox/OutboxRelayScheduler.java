package com.portfolio.ecommerce.messaging.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Dispara o relay do outbox periodicamente; toda a lógica fica no service transacional. */
@Component
public class OutboxRelayScheduler {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayScheduler.class);

    private final OutboxService outboxService;

    public OutboxRelayScheduler(OutboxService outboxService) {
        this.outboxService = outboxService;
    }

    @Scheduled(
            fixedDelayString = "${app.outbox.relay-interval-ms}",
            initialDelayString = "${app.outbox.relay-initial-delay-ms}")
    public void publishPending() {
        int published = outboxService.publishPending();
        if (published > 0) {
            log.info("{} evento(s) do outbox publicados no RabbitMQ", published);
        }
    }
}
