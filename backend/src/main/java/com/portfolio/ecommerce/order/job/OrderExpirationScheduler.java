package com.portfolio.ecommerce.order.job;

import com.portfolio.ecommerce.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Job de expiração: pedidos PENDING_PAYMENT vencidos são cancelados e o estoque é liberado. */
@Component
public class OrderExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderExpirationScheduler.class);

    private final OrderService orderService;

    public OrderExpirationScheduler(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(
            fixedDelayString = "${app.orders.expiration-interval-ms}",
            initialDelayString = "${app.orders.expiration-initial-delay-ms}")
    public void expireOverdueOrders() {
        int expired = orderService.expireOverdueOrders();
        if (expired > 0) {
            log.info("{} pedido(s) expirado(s) e estoque liberado", expired);
        }
    }
}
