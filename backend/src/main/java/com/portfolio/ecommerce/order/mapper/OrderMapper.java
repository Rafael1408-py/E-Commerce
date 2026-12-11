package com.portfolio.ecommerce.order.mapper;

import com.portfolio.ecommerce.order.dto.OrderItemResponse;
import com.portfolio.ecommerce.order.dto.OrderResponse;
import com.portfolio.ecommerce.order.dto.OrderStatusHistoryResponse;
import com.portfolio.ecommerce.order.dto.OrderSummaryResponse;
import com.portfolio.ecommerce.order.dto.ShippingAddressResponse;
import com.portfolio.ecommerce.order.entity.Order;
import com.portfolio.ecommerce.order.entity.OrderItem;
import com.portfolio.ecommerce.order.entity.OrderStatusHistory;
import org.springframework.stereotype.Component;

import java.util.List;

/** Conversor manual entre o pedido e seus DTOs. Sempre executado dentro da transação de leitura. */
@Component
public class OrderMapper {

    public OrderSummaryResponse toSummary(Order order) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                order.getTotal(),
                order.getTotalItems(),
                order.getCreatedAt());
    }

    public OrderResponse toResponse(Order order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(this::toItem)
                .toList();
        List<OrderStatusHistoryResponse> history = order.getHistory().stream()
                .map(this::toHistory)
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus(),
                order.getSubtotal(),
                order.getShippingCost(),
                order.getTotal(),
                order.getTotalItems(),
                toShippingAddress(order),
                items,
                history,
                order.getCreatedAt(),
                order.getUpdatedAt());
    }

    private OrderItemResponse toItem(OrderItem item) {
        return new OrderItemResponse(
                item.getProductId(),
                item.getProductName(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLineTotal());
    }

    private OrderStatusHistoryResponse toHistory(OrderStatusHistory entry) {
        return new OrderStatusHistoryResponse(
                entry.getFromStatus(),
                entry.getToStatus(),
                entry.getReason(),
                entry.getChangedAt());
    }

    private ShippingAddressResponse toShippingAddress(Order order) {
        var address = order.getShippingAddress();
        return new ShippingAddressResponse(
                address.getLabel(),
                address.getStreet(),
                address.getNumber(),
                address.getComplement(),
                address.getDistrict(),
                address.getCity(),
                address.getState(),
                address.getZipCode());
    }
}
