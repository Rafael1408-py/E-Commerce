package com.portfolio.ecommerce.admin.dto;

import com.portfolio.ecommerce.order.entity.OrderStatus;

/** Quantidade de pedidos agrupada por status no período do dashboard. */
public record OrderStatusCountResponse(
        OrderStatus status,
        long count
) {
}
