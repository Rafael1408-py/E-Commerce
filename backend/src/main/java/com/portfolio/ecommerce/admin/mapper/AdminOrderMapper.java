package com.portfolio.ecommerce.admin.mapper;

import com.portfolio.ecommerce.admin.dto.AdminOrderResponse;
import com.portfolio.ecommerce.admin.dto.AdminOrderSummaryResponse;
import com.portfolio.ecommerce.order.entity.Order;
import com.portfolio.ecommerce.order.mapper.OrderMapper;
import org.springframework.stereotype.Component;

/** Adapta o pedido do domínio aos DTOs do painel, incluindo os dados do cliente. */
@Component
public class AdminOrderMapper {

    private final OrderMapper orderMapper;

    public AdminOrderMapper(OrderMapper orderMapper) {
        this.orderMapper = orderMapper;
    }

    public AdminOrderSummaryResponse toSummary(Order order) {
        return new AdminOrderSummaryResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUser().getName(),
                order.getUser().getEmail(),
                order.getStatus(),
                order.getTotal(),
                order.getTotalItems(),
                order.getCreatedAt());
    }

    public AdminOrderResponse toResponse(Order order) {
        return new AdminOrderResponse(
                order.getUser().getName(),
                order.getUser().getEmail(),
                orderMapper.toResponse(order));
    }
}
