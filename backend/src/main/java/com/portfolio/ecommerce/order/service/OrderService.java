package com.portfolio.ecommerce.order.service;

import com.portfolio.ecommerce.cart.entity.Cart;
import com.portfolio.ecommerce.cart.entity.CartItem;
import com.portfolio.ecommerce.cart.repository.CartRepository;
import com.portfolio.ecommerce.catalog.entity.Product;
import com.portfolio.ecommerce.common.dto.PageResponse;
import com.portfolio.ecommerce.common.exception.BadRequestException;
import com.portfolio.ecommerce.common.exception.ConflictException;
import com.portfolio.ecommerce.common.exception.ResourceNotFoundException;
import com.portfolio.ecommerce.config.OrderProperties;
import com.portfolio.ecommerce.inventory.event.StockUpdatedEvent;
import com.portfolio.ecommerce.inventory.service.InventoryService;
import com.portfolio.ecommerce.messaging.outbox.OutboxService;
import com.portfolio.ecommerce.notification.event.OrderNotificationEvent;
import com.portfolio.ecommerce.notification.event.OrderNotificationType;
import com.portfolio.ecommerce.order.dto.CheckoutResult;
import com.portfolio.ecommerce.order.dto.CreateOrderRequest;
import com.portfolio.ecommerce.order.dto.OrderResponse;
import com.portfolio.ecommerce.order.dto.OrderSummaryResponse;
import com.portfolio.ecommerce.order.entity.Order;
import com.portfolio.ecommerce.order.entity.OrderItem;
import com.portfolio.ecommerce.order.entity.OrderStatus;
import com.portfolio.ecommerce.order.entity.OrderStatusHistory;
import com.portfolio.ecommerce.order.entity.ShippingAddress;
import com.portfolio.ecommerce.order.event.OrderCreatedEvent;
import com.portfolio.ecommerce.order.mapper.OrderMapper;
import com.portfolio.ecommerce.order.repository.OrderRepository;
import com.portfolio.ecommerce.user.entity.Address;
import com.portfolio.ecommerce.user.repository.AddressRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Regras de checkout, consulta, cancelamento e expiração de pedidos. */
@Service
public class OrderService {

    private static final BigDecimal FREE_SHIPPING = new BigDecimal("0.00");
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 100;

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final AddressRepository addressRepository;
    private final InventoryService inventoryService;
    private final OutboxService outboxService;
    private final OrderMapper orderMapper;
    private final OrderProperties orderProperties;
    private final EntityManager entityManager;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository,
                        CartRepository cartRepository,
                        AddressRepository addressRepository,
                        InventoryService inventoryService,
                        OutboxService outboxService,
                        OrderMapper orderMapper,
                        OrderProperties orderProperties,
                        EntityManager entityManager,
                        Clock clock) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.addressRepository = addressRepository;
        this.inventoryService = inventoryService;
        this.outboxService = outboxService;
        this.orderMapper = orderMapper;
        this.orderProperties = orderProperties;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    /**
     * Checkout idempotente. O advisory lock por (usuário, chave) serializa requisições concorrentes
     * com a mesma chave; a reserva de estoque é atômica e tudo (pedido, baixa do carrinho e evento
     * do outbox) acontece na mesma transação.
     */
    @Transactional
    public CheckoutResult checkout(UUID userId, String idempotencyKey, CreateOrderRequest request) {
        String key = normalizeIdempotencyKey(idempotencyKey);
        lockIdempotencyKey(userId, key);

        Optional<Order> existing = orderRepository.findByUserIdAndIdempotencyKey(userId, key);
        if (existing.isPresent()) {
            return new CheckoutResult(orderMapper.toResponse(existing.get()), false);
        }

        Cart cart = cartRepository.findByUserId(userId)
                .filter(found -> !found.getItems().isEmpty())
                .orElseThrow(() -> new BadRequestException("Seu carrinho está vazio"));

        Address address = addressRepository.findByIdAndUserId(request.addressId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Endereço não encontrado"));

        List<CartItem> cartItems = cart.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();
        validateAvailability(cartItems);

        Instant now = clock.instant();
        UUID orderId = UUID.randomUUID();
        String orderNumber = generateOrderNumber(orderId, now);
        BigDecimal subtotal = calculateSubtotal(cartItems);
        int totalItems = cartItems.stream().mapToInt(CartItem::getQuantity).sum();

        Order order = new Order(
                orderId,
                orderNumber,
                cart.getUser(),
                OrderStatus.PENDING_PAYMENT,
                subtotal,
                FREE_SHIPPING,
                subtotal.add(FREE_SHIPPING),
                totalItems,
                shippingAddressOf(address),
                key,
                now,
                now);
        for (CartItem cartItem : cartItems) {
            Product product = cartItem.getProduct();
            order.addItem(new OrderItem(
                    null,
                    product.getId(),
                    product.getName(),
                    product.getPrice(),
                    cartItem.getQuantity(),
                    lineTotal(product.getPrice(), cartItem.getQuantity())));
        }
        order.addHistory(new OrderStatusHistory(
                null, null, OrderStatus.PENDING_PAYMENT, "Pedido criado", now));

        // A linha do pedido precisa existir antes das movimentações de estoque (FK order_id).
        orderRepository.saveAndFlush(order);

        for (CartItem cartItem : cartItems) {
            Product product = cartItem.getProduct();
            if (!inventoryService.reserve(product.getId(), cartItem.getQuantity(), orderId)) {
                throw new ConflictException("Estoque insuficiente para: " + product.getName());
            }
        }

        outboxService.record(
                "Order",
                orderId.toString(),
                "OrderCreated",
                "order.created",
                new OrderCreatedEvent(
                        orderId,
                        orderNumber,
                        userId,
                        subtotal,
                        order.getItems().stream()
                                .map(OrderService::toEventItem)
                                .toList(),
                        request.paymentToken(),
                        now));

        outboxService.record(
                "Order",
                orderId.toString(),
                "StockUpdated",
                "stock.updated",
                new StockUpdatedEvent(
                        cartItems.stream().map(item -> item.getProduct().getId()).toList(),
                        orderId,
                        "RESERVED",
                        now));

        cart.clearItems();
        cart.setUpdatedAt(now);
        cartRepository.save(cart);

        return new CheckoutResult(orderMapper.toResponse(order), true);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> list(UUID userId, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<Order> orders = orderRepository.findByUserId(
                userId,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.from(orders.map(orderMapper::toSummary));
    }

    @Transactional(readOnly = true)
    public OrderResponse get(UUID userId, UUID orderId) {
        return orderRepository.findByIdAndUserId(orderId, userId)
                .map(orderMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado"));
    }

    @Transactional
    public OrderResponse cancel(UUID userId, UUID orderId) {
        Order order = orderRepository.findForUpdateByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado"));
        if (!order.getStatus().isCancellable()) {
            throw new ConflictException("Este pedido não pode mais ser cancelado");
        }
        cancelLocked(order, "Cancelado pelo cliente");
        return orderMapper.toResponse(order);
    }

    /** Cancelamento feito pelo painel: mesmas regras do cliente, com motivo administrativo. */
    @Transactional
    public OrderResponse cancelByAdmin(UUID orderId, String reason) {
        Order order = orderRepository.findForUpdateById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado"));
        if (!order.getStatus().isCancellable()) {
            throw new ConflictException("Este pedido não pode mais ser cancelado");
        }
        cancelLocked(order, normalizeReason(reason, "Cancelado pelo administrador"));
        return orderMapper.toResponse(order);
    }

    /** Avança pedidos pagos para SHIPPED e SHIPPED para DELIVERED, validando a máquina de estados. */
    @Transactional
    public OrderResponse updateFulfillment(UUID orderId, OrderStatus target, String reason) {
        if (target != OrderStatus.SHIPPED && target != OrderStatus.DELIVERED) {
            throw new BadRequestException("O status de envio deve ser SHIPPED ou DELIVERED");
        }
        Order order = orderRepository.findForUpdateById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado"));
        if (!order.getStatus().canTransitionTo(target)) {
            throw new ConflictException(
                    "Não é possível alterar o pedido de " + order.getStatus() + " para " + target);
        }

        String defaultReason = target == OrderStatus.SHIPPED
                ? "Pedido enviado pelo administrador"
                : "Pedido entregue";
        order.transitionTo(target, normalizeReason(reason, defaultReason), clock.instant());
        return orderMapper.toResponse(orderRepository.save(order));
    }

    /** Cancela pedidos PENDING_PAYMENT vencidos e libera o estoque reservado. */
    @Transactional
    public int expireOverdueOrders() {
        Instant cutoff = clock.instant().minus(Duration.ofMinutes(orderProperties.expirationMinutes()));
        List<Order> overdue = orderRepository.findByStatusAndCreatedAtBefore(
                OrderStatus.PENDING_PAYMENT, cutoff);
        for (Order order : overdue) {
            cancelLocked(order, "Pedido expirado por falta de pagamento");
        }
        return overdue.size();
    }

    private void cancelLocked(Order order, String reason) {
        OrderStatus previousStatus = order.getStatus();
        Instant now = clock.instant();
        order.transitionTo(OrderStatus.CANCELLED, reason, now);

        List<UUID> productIds = order.getItems().stream()
                .map(OrderItem::getProductId)
                .filter(id -> id != null)
                .toList();
        for (OrderItem item : order.getItems()) {
            if (item.getProductId() == null) {
                continue;
            }
            if (previousStatus == OrderStatus.PAID) {
                // O pagamento já havia dado baixa definitiva; devolve ao estoque físico.
                inventoryService.restock(item.getProductId(), item.getQuantity(), order.getId());
            } else {
                inventoryService.release(item.getProductId(), item.getQuantity(), order.getId());
            }
        }
        orderRepository.save(order);

        if (!productIds.isEmpty()) {
            outboxService.record(
                    "Order",
                    order.getId().toString(),
                    "StockUpdated",
                    "stock.updated",
                    new StockUpdatedEvent(productIds, order.getId(), "ORDER_CANCELLED", now));
        }
        outboxService.record(
                "Order",
                order.getId().toString(),
                "OrderCancelled",
                "order.cancelled",
                new OrderNotificationEvent(
                        OrderNotificationType.ORDER_CANCELLED,
                        order.getId(),
                        order.getOrderNumber(),
                        order.getUser().getEmail(),
                        order.getUser().getName(),
                        order.getTotal(),
                        reason,
                        now));
    }

    private void lockIdempotencyKey(UUID userId, String key) {
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(hashtextextended(:key, 0))")
                .setParameter("key", userId + ":" + key)
                .getResultList();
    }

    private static void validateAvailability(List<CartItem> cartItems) {
        for (CartItem cartItem : cartItems) {
            Product product = cartItem.getProduct();
            if (!product.isActive()) {
                throw new ConflictException("Produto indisponível: " + product.getName());
            }
            if (product.getAvailableStock() < cartItem.getQuantity()) {
                throw new ConflictException("Estoque insuficiente para: " + product.getName());
            }
        }
    }

    private static BigDecimal calculateSubtotal(List<CartItem> cartItems) {
        return cartItems.stream()
                .map(item -> lineTotal(item.getProduct().getPrice(), item.getQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal lineTotal(BigDecimal unitPrice, int quantity) {
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    private static ShippingAddress shippingAddressOf(Address address) {
        return new ShippingAddress(
                address.getLabel(),
                address.getStreet(),
                address.getNumber(),
                address.getComplement(),
                address.getDistrict(),
                address.getCity(),
                address.getState(),
                address.getZipCode());
    }

    private static OrderCreatedEvent.Item toEventItem(OrderItem item) {
        return new OrderCreatedEvent.Item(
                item.getProductId(),
                item.getProductName(),
                item.getQuantity(),
                item.getUnitPrice());
    }

    private static String normalizeReason(String reason, String fallback) {
        if (reason == null || reason.isBlank()) {
            return fallback;
        }
        String trimmed = reason.trim();
        if (trimmed.length() > 255) {
            throw new BadRequestException("O motivo deve ter no máximo 255 caracteres");
        }
        return trimmed;
    }

    private static String normalizeIdempotencyKey(String key) {
        if (key == null || key.isBlank()) {
            throw new BadRequestException("O header Idempotency-Key é obrigatório");
        }
        String trimmed = key.trim();
        if (trimmed.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new BadRequestException("O Idempotency-Key deve ter no máximo 100 caracteres");
        }
        return trimmed;
    }

    private static String generateOrderNumber(UUID orderId, Instant now) {
        String date = DateTimeFormatter.BASIC_ISO_DATE.format(LocalDate.ofInstant(now, ZoneOffset.UTC));
        String suffix = orderId.toString().replace("-", "")
                .substring(0, 12)
                .toUpperCase(Locale.ROOT);
        return "ORD-" + date + "-" + suffix;
    }
}
