package com.portfolio.ecommerce.notification.service;

import com.portfolio.ecommerce.config.NotificationProperties;
import com.portfolio.ecommerce.notification.event.OrderNotificationEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.time.ZoneId;

/** Compõe e envia os e-mails transacionais do pedido via SMTP (Mailpit em desenvolvimento). */
@Service
public class EmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("America/Sao_Paulo"));

    private final JavaMailSender mailSender;
    private final NotificationProperties properties;

    public EmailNotificationService(JavaMailSender mailSender, NotificationProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    public void send(OrderNotificationEvent event) {
        if (!properties.enabled()) {
            log.debug("Notificações desabilitadas; e-mail de {} não enviado", event.type());
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(event.recipientEmail());
        message.setSubject(subject(event));
        message.setText(body(event));
        mailSender.send(message);

        log.info("E-mail {} enviado para {} (pedido {})",
                event.type(), event.recipientEmail(), event.orderNumber());
    }

    private static String subject(OrderNotificationEvent event) {
        return switch (event.type()) {
            case ORDER_PAID -> "Pedido " + event.orderNumber() + " confirmado";
            case PAYMENT_DECLINED -> "Pagamento recusado - pedido " + event.orderNumber();
            case ORDER_CANCELLED -> "Pedido " + event.orderNumber() + " cancelado";
        };
    }

    private static String body(OrderNotificationEvent event) {
        String greeting = "Olá, " + event.customerName() + "!\n\n";
        String details = switch (event.type()) {
            case ORDER_PAID -> """
                    Recebemos a confirmação do pagamento do seu pedido.
                    O estoque já foi separado e em breve ele será enviado.
                    """;
            case PAYMENT_DECLINED -> """
                    Infelizmente o pagamento do seu pedido foi recusado.
                    O estoque reservado foi liberado. Você pode tentar novamente com outro método.
                    """;
            case ORDER_CANCELLED -> """
                    Seu pedido foi cancelado.
                    Se o pagamento já havia sido aprovado, o estorno é simulado nesta versão do projeto.
                    """;
        };

        StringBuilder text = new StringBuilder(greeting)
                .append(details)
                .append("\nPedido: ").append(event.orderNumber())
                .append("\nTotal: R$ ").append(event.total())
                .append("\nData: ").append(DATE_TIME.format(event.occurredAt()));
        if (event.reason() != null && !event.reason().isBlank()) {
            text.append("\nDetalhe: ").append(event.reason());
        }
        return text.append("\n\nEquipe Loja.").toString();
    }
}
