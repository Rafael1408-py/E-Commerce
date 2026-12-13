package com.portfolio.ecommerce.admin.service;

import com.portfolio.ecommerce.admin.dto.AdminOrderResponse;
import com.portfolio.ecommerce.admin.dto.AdminOrderSummaryResponse;
import com.portfolio.ecommerce.admin.dto.UpdateOrderStatusRequest;
import com.portfolio.ecommerce.admin.mapper.AdminOrderMapper;
import com.portfolio.ecommerce.common.dto.PageResponse;
import com.portfolio.ecommerce.common.exception.ResourceNotFoundException;
import com.portfolio.ecommerce.order.entity.Order;
import com.portfolio.ecommerce.order.entity.OrderStatus;
import com.portfolio.ecommerce.order.repository.OrderRepository;
import com.portfolio.ecommerce.order.repository.OrderSpecifications;
import com.portfolio.ecommerce.order.service.OrderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

/** Consulta e operação administrativa dos pedidos de todos os clientes. */
@Service
public class AdminOrderService {

    private static final int MAX_PAGE_SIZE = 100;

    private final OrderRepository orderRepository;
    private final OrderService orderService;
    private final AdminOrderMapper adminOrderMapper;

    public AdminOrderService(OrderRepository orderRepository,
                             OrderService orderService,
                             AdminOrderMapper adminOrderMapper) {
        this.orderRepository = orderRepository;
        this.orderService = orderService;
        this.adminOrderMapper = adminOrderMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminOrderSummaryResponse> list(OrderStatus status, String q,
                                                        LocalDate from, LocalDate to,
                                                        int page, int size) {
        Page<Order> orders = orderRepository.findAll(
                OrderSpecifications.filter(status, startOf(from), endOf(to), q),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                        Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.from(orders.map(adminOrderMapper::toSummary));
    }

    @Transactional(readOnly = true)
    public AdminOrderResponse get(UUID id) {
        return orderRepository.findForAdminById(id)
                .map(adminOrderMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado"));
    }

    /** Cancela ou avança o status; as regras e a liberação de estoque ficam no OrderService. */
    @Transactional
    public AdminOrderResponse updateStatus(UUID id, UpdateOrderStatusRequest request) {
        if (request.status() == OrderStatus.CANCELLED) {
            orderService.cancelByAdmin(id, request.reason());
        } else {
            orderService.updateFulfillment(id, request.status(), request.reason());
        }
        return orderRepository.findForAdminById(id)
                .map(adminOrderMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado"));
    }

    private static Instant startOf(LocalDate date) {
        return date == null ? null : date.atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private static Instant endOf(LocalDate date) {
        // O fim é exclusivo, então um filtro "até 13/12" inclui o dia 13 inteiro.
        return date == null ? null : date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
