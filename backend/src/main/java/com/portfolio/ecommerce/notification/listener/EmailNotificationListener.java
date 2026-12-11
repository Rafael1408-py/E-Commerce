package com.portfolio.ecommerce.notification.listener;

import com.portfolio.ecommerce.messaging.EventEnvelopeMapper;
import com.portfolio.ecommerce.messaging.NotificationTopologyConfig;
import com.portfolio.ecommerce.messaging.ProcessedMessageGuard;
import com.portfolio.ecommerce.notification.event.OrderNotificationEvent;
import com.portfolio.ecommerce.notification.service.EmailNotificationService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Consome a fila única de notificações e envia o e-mail correspondente ao tipo do evento. */
@Component
public class EmailNotificationListener {

    private static final String CONSUMER = "email-notification-listener";

    private final EmailNotificationService emailNotificationService;
    private final EventEnvelopeMapper envelopeMapper;
    private final ProcessedMessageGuard processedMessageGuard;

    public EmailNotificationListener(EmailNotificationService emailNotificationService,
                                     EventEnvelopeMapper envelopeMapper,
                                     ProcessedMessageGuard processedMessageGuard) {
        this.emailNotificationService = emailNotificationService;
        this.envelopeMapper = envelopeMapper;
        this.processedMessageGuard = processedMessageGuard;
    }

    @RabbitListener(queues = NotificationTopologyConfig.NOTIFICATION_EMAIL_QUEUE)
    @Transactional
    public void onNotification(Message message) {
        OrderNotificationEvent event = envelopeMapper.payload(message, OrderNotificationEvent.class);
        if (!processedMessageGuard.claim(envelopeMapper.messageId(message), CONSUMER)) {
            return;
        }
        emailNotificationService.send(event);
    }
}
