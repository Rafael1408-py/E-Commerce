package com.portfolio.ecommerce.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.portfolio.ecommerce.messaging.NotificationTopologyConfig;
import com.portfolio.ecommerce.messaging.OrderEventsTopologyConfig;
import com.portfolio.ecommerce.messaging.PaymentResultTopologyConfig;
import com.portfolio.ecommerce.messaging.StockEventsTopologyConfig;
import com.portfolio.ecommerce.messaging.outbox.OutboxService;
import com.portfolio.ecommerce.order.listener.OrderPaymentListener;
import com.portfolio.ecommerce.order.service.OrderService;
import com.portfolio.ecommerce.payment.gateway.TransientPaymentException;
import com.portfolio.ecommerce.payment.listener.PaymentProcessorListener;
import com.portfolio.ecommerce.security.JwtService;
import com.portfolio.ecommerce.support.IntegrationTestBase;
import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Integração de pedidos: checkout idempotente, reserva de estoque, cancelamento, expiração e outbox. */
class OrderIntegrationTest extends IntegrationTestBase {

    private static final String ADMIN_CATEGORIES = "/api/admin/categories";
    private static final String ADMIN_PRODUCTS = "/api/admin/products";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrderService orderService;

    @Autowired
    private OutboxService outboxService;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private PaymentProcessorListener paymentProcessor;

    @Autowired
    private OrderPaymentListener orderPaymentListener;

    @BeforeEach
    void resetDatabase() {
        rabbitAdmin.purgeQueue(OrderEventsTopologyConfig.ORDER_CREATED_QUEUE, false);
        rabbitAdmin.purgeQueue(PaymentResultTopologyConfig.PAYMENT_RESULT_QUEUE, false);
        rabbitAdmin.purgeQueue(StockEventsTopologyConfig.CATALOG_CACHE_EVICTION_QUEUE, false);
        rabbitAdmin.purgeQueue(NotificationTopologyConfig.NOTIFICATION_EMAIL_QUEUE, false);
        jdbcTemplate.update("DELETE FROM payments");
        jdbcTemplate.update("DELETE FROM processed_messages");
        jdbcTemplate.update("DELETE FROM order_status_history");
        jdbcTemplate.update("DELETE FROM order_items");
        jdbcTemplate.update("DELETE FROM stock_movements");
        jdbcTemplate.update("DELETE FROM orders");
        jdbcTemplate.update("DELETE FROM outbox_events");
        jdbcTemplate.update("DELETE FROM cart_items");
        jdbcTemplate.update("DELETE FROM carts");
        jdbcTemplate.update("DELETE FROM product_images");
        jdbcTemplate.update("DELETE FROM products");
        jdbcTemplate.update("DELETE FROM categories");
    }

    @Test
    void checkoutRequiresAuthenticationAndIdempotencyKey() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("addressId", UUID.randomUUID()))))
                .andExpect(status().isUnauthorized());

        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        String productId = createProduct("SKU-ORD-0", "Produto", "10.00", 5,
                createCategory("Geral", adminToken()).get("id").asText()).get("id").asText();
        addToCart(customer.token(), productId, 1);

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(addressId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customer.token())
                        .header("Idempotency-Key", "   ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(addressId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void checkoutCreatesOrderReservesStockClearsCartAndIsIdempotent() throws Exception {
        String categoryId = createCategory("Áudio", adminToken()).get("id").asText();
        String productId = createProduct("SKU-ORD-1", "Fone", "100.00", 5, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        addToCart(customer.token(), productId, 2);

        String first = mockMvc.perform(post("/api/orders")
                        .header("Authorization", customer.token())
                        .header("Idempotency-Key", "checkout-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(addressId)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.orderNumber").isNotEmpty())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.subtotal").value(200.00))
                .andExpect(jsonPath("$.shippingCost").value(0.00))
                .andExpect(jsonPath("$.total").value(200.00))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].productName").value("Fone"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].unitPrice").value(100.00))
                .andExpect(jsonPath("$.items[0].lineTotal").value(200.00))
                .andExpect(jsonPath("$.shippingAddress.label").value("Casa"))
                .andExpect(jsonPath("$.shippingAddress.city").value("São Paulo"))
                .andExpect(jsonPath("$.statusHistory.length()").value(1))
                .andExpect(jsonPath("$.statusHistory[0].fromStatus").isEmpty())
                .andExpect(jsonPath("$.statusHistory[0].toStatus").value("PENDING_PAYMENT"))
                .andReturn().getResponse().getContentAsString();

        String orderId = objectMapper.readTree(first).get("id").asText();
        assertThat(outboxCount("PENDING")).isEqualTo(2);
        assertThat(stockReserved(productId)).isEqualTo(2);
        assertThat(stockMovementCount(productId, "RESERVE")).isEqualTo(1);
        assertThat(cartItemCount(customer.id())).isZero();

        // Replay idempotente: mesma chave devolve o mesmo pedido, sem reservar de novo.
        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customer.token())
                        .header("Idempotency-Key", "checkout-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(addressId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.orderNumber").value(
                        objectMapper.readTree(first).get("orderNumber").asText()));

        assertThat(orderCount()).isEqualTo(1);
        assertThat(stockReserved(productId)).isEqualTo(2);
        assertThat(cartItemCount(customer.id())).isZero();
    }

    @Test
    void insufficientStockRejectsCheckoutAndKeepsCart() throws Exception {
        String categoryId = createCategory("Casa", adminToken()).get("id").asText();
        String productId = createProduct("SKU-ORD-2", "Luminária", "50.00", 2, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        addToCart(customer.token(), productId, 2);

        // O estoque cai depois de o item já estar no carrinho (o carrinho não reserva).
        updateProduct(productId, "SKU-ORD-2", "Luminária", "50.00", 1, categoryId, true);

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customer.token())
                        .header("Idempotency-Key", "checkout-sem-estoque")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(addressId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Estoque insuficiente para: Luminária"));

        assertThat(orderCount()).isZero();
        assertThat(stockReserved(productId)).isZero();
        assertThat(cartItemCount(customer.id())).isEqualTo(2);
        assertThat(outboxCount("PENDING")).isZero();
    }

    @Test
    void ordersAreIsolatedPerUserAndCancellationReleasesStock() throws Exception {
        String categoryId = createCategory("Acessórios", adminToken()).get("id").asText();
        String productId = createProduct("SKU-ORD-3", "Cabo", "25.00", 5, categoryId)
                .get("id").asText();
        Customer owner = registerCustomer();
        Customer other = registerCustomer();
        String ownerAddress = createAddress(owner.token());
        addToCart(owner.token(), productId, 2);

        String created = checkout(owner.token(), "cancel-1", ownerAddress)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String orderId = objectMapper.readTree(created).get("id").asText();

        mockMvc.perform(get("/api/orders/" + orderId).header("Authorization", other.token()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header("Authorization", other.token()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/orders/" + orderId).header("Authorization", owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header("Authorization", owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.statusHistory.length()").value(2))
                .andExpect(jsonPath("$.statusHistory[1].fromStatus").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.statusHistory[1].toStatus").value("CANCELLED"));

        assertThat(stockReserved(productId)).isZero();
        assertThat(stockMovementCount(productId, "RELEASE")).isEqualTo(1);

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header("Authorization", owner.token()))
                .andExpect(status().isConflict());
    }

    @Test
    void overdueOrderExpiresAndReleasesStock() throws Exception {
        String categoryId = createCategory("Escritório", adminToken()).get("id").asText();
        String productId = createProduct("SKU-ORD-4", "Cadeira", "300.00", 3, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        addToCart(customer.token(), productId, 2);

        String created = checkout(customer.token(), "expire-1", addressId)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String orderId = objectMapper.readTree(created).get("id").asText();

        jdbcTemplate.update("UPDATE orders SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.from(Instant.now().minus(31, ChronoUnit.MINUTES)),
                UUID.fromString(orderId));

        assertThat(orderService.expireOverdueOrders()).isEqualTo(1);

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM orders WHERE id = ?", String.class, UUID.fromString(orderId));
        assertThat(status).isEqualTo("CANCELLED");
        assertThat(stockReserved(productId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM order_status_history WHERE order_id = ?",
                Integer.class, UUID.fromString(orderId))).isEqualTo(2);
        assertThat(orderService.expireOverdueOrders()).isZero();
    }

    @Test
    void outboxRelayPublishesOrderCreatedToRabbitMq() throws Exception {
        String categoryId = createCategory("Livros", adminToken()).get("id").asText();
        String productId = createProduct("SKU-ORD-5", "Livro", "40.00", 3, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        addToCart(customer.token(), productId, 1);

        String created = checkout(customer.token(), "outbox-1", addressId)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String orderNumber = objectMapper.readTree(created).get("orderNumber").asText();

        assertThat(outboxCount("PENDING")).isEqualTo(2);
        assertThat(outboxService.publishPending()).isEqualTo(2);
        assertThat(outboxCount("PUBLISHED")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM outbox_events WHERE published_at IS NOT NULL",
                Integer.class)).isEqualTo(2);

        Message message = rabbitTemplate.receive(OrderEventsTopologyConfig.ORDER_CREATED_QUEUE, 5_000);
        assertThat(message).isNotNull();
        assertThat(message.getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(message.getMessageProperties().getHeaders().get("eventType")).isEqualTo("OrderCreated");
        assertThat(new String(message.getBody(), StandardCharsets.UTF_8)).contains(orderNumber);
    }

    @Test
    void approvedPaymentConfirmsOrderAndCommitsStock() throws Exception {
        String categoryId = createCategory("Pagamentos", adminToken()).get("id").asText();
        String productId = createProduct("SKU-PAY-1", "Fone pago", "100.00", 5, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        addToCart(customer.token(), productId, 2);

        String created = checkout(customer.token(), "pay-approve-1", addressId, "sim_approve")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String orderId = objectMapper.readTree(created).get("id").asText();

        assertThat(outboxService.publishPending()).isEqualTo(2);
        Message orderCreated = receiveMessage(OrderEventsTopologyConfig.ORDER_CREATED_QUEUE);
        paymentProcessor.process(orderCreated);

        assertThat(paymentCount(orderId)).isEqualTo(1);
        assertThat(paymentStatus(orderId)).isEqualTo("APPROVED");
        assertThat(outboxCount("PENDING")).isEqualTo(1);

        assertThat(outboxService.publishPending()).isEqualTo(1);
        Message paymentResult = receiveMessage(PaymentResultTopologyConfig.PAYMENT_RESULT_QUEUE);
        orderPaymentListener.onPaymentResult(paymentResult);

        assertThat(orderStatus(orderId)).isEqualTo("PAID");
        assertThat(stockOnHand(productId)).isEqualTo(3);
        assertThat(stockReserved(productId)).isZero();
        assertThat(stockMovementCount(productId, "COMMIT")).isEqualTo(1);
        assertThat(pendingRoutingKeys())
                .containsExactly("notification.requested", "stock.updated");

        // Reentrega das mesmas mensagens: os consumidores idempotentes não duplicam efeitos.
        paymentProcessor.process(orderCreated);
        orderPaymentListener.onPaymentResult(paymentResult);
        assertThat(paymentCount(orderId)).isEqualTo(1);
        assertThat(stockMovementCount(productId, "COMMIT")).isEqualTo(1);
        assertThat(outboxCount("PENDING")).isEqualTo(2);
    }

    @Test
    void declinedPaymentMarksOrderFailedAndReleasesStock() throws Exception {
        String categoryId = createCategory("Recusas", adminToken()).get("id").asText();
        String productId = createProduct("SKU-PAY-2", "Fone recusado", "100.00", 5, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        addToCart(customer.token(), productId, 2);

        String created = checkout(customer.token(), "pay-decline-1", addressId, "sim_decline")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String orderId = objectMapper.readTree(created).get("id").asText();

        assertThat(outboxService.publishPending()).isEqualTo(2);
        paymentProcessor.process(receiveMessage(OrderEventsTopologyConfig.ORDER_CREATED_QUEUE));

        assertThat(paymentStatus(orderId)).isEqualTo("DECLINED");
        assertThat(outboxService.publishPending()).isEqualTo(1);
        orderPaymentListener.onPaymentResult(
                receiveMessage(PaymentResultTopologyConfig.PAYMENT_RESULT_QUEUE));

        assertThat(orderStatus(orderId)).isEqualTo("PAYMENT_FAILED");
        assertThat(stockOnHand(productId)).isEqualTo(5);
        assertThat(stockReserved(productId)).isZero();
        assertThat(stockMovementCount(productId, "COMMIT")).isZero();
        assertThat(stockMovementCount(productId, "RELEASE")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT reason FROM order_status_history "
                        + "WHERE order_id = ? AND to_status = 'PAYMENT_FAILED'",
                String.class, UUID.fromString(orderId))).contains("Pagamento recusado");
        assertThat(pendingRoutingKeys())
                .containsExactly("notification.requested", "stock.updated");
    }

    @Test
    void transientGatewayFailureRollsBackAndLeavesOrderPending() throws Exception {
        String categoryId = createCategory("Falhas", adminToken()).get("id").asText();
        String productId = createProduct("SKU-PAY-3", "Fone instável", "100.00", 5, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        addToCart(customer.token(), productId, 2);

        String created = checkout(customer.token(), "pay-error-1", addressId, "sim_error")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String orderId = objectMapper.readTree(created).get("id").asText();

        assertThat(outboxService.publishPending()).isEqualTo(2);
        Message orderCreated = receiveMessage(OrderEventsTopologyConfig.ORDER_CREATED_QUEUE);

        assertThatThrownBy(() -> paymentProcessor.process(orderCreated))
                .isInstanceOf(TransientPaymentException.class);

        assertThat(paymentCount(orderId)).isZero();
        assertThat(orderStatus(orderId)).isEqualTo("PENDING_PAYMENT");
        assertThat(stockReserved(productId)).isEqualTo(2);
        assertThat(processedMessageCount("payment-processor")).isZero();
    }

    @Test
    void legacyOrderCreatedWithoutPaymentTokenIsAcknowledgedAndLeftPending() throws Exception {
        String categoryId = createCategory("Legado", adminToken()).get("id").asText();
        String productId = createProduct("SKU-PAY-4", "Fone legado", "100.00", 5, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        addToCart(customer.token(), productId, 1);

        String created = checkout(customer.token(), "pay-legacy-1", addressId, "sim_approve")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String orderId = objectMapper.readTree(created).get("id").asText();

        assertThat(outboxService.publishPending()).isEqualTo(2);
        Message orderCreated = receiveMessage(OrderEventsTopologyConfig.ORDER_CREATED_QUEUE);
        ObjectNode payload = (ObjectNode) objectMapper.readTree(orderCreated.getBody());
        payload.remove("paymentToken");
        Message legacy = new Message(
                objectMapper.writeValueAsBytes(payload), orderCreated.getMessageProperties());

        paymentProcessor.process(legacy);

        assertThat(paymentCount(orderId)).isZero();
        assertThat(orderStatus(orderId)).isEqualTo("PENDING_PAYMENT");
        assertThat(stockReserved(productId)).isEqualTo(1);
        assertThat(outboxCount("PENDING")).isZero();
        assertThat(processedMessageCount("payment-processor")).isEqualTo(1);
    }

    @Test
    void concurrentCheckoutsNeverOversell() throws Exception {
        String categoryId = createCategory("Concorrência", adminToken()).get("id").asText();
        String productId = createProduct("SKU-ORD-6", "Última unidade", "10.00", 3, categoryId)
                .get("id").asText();

        List<Customer> customers = new ArrayList<>();
        List<String> addressIds = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Customer customer = registerCustomer();
            customers.add(customer);
            addressIds.add(createAddress(customer.token()));
            addToCart(customer.token(), productId, 1);
        }

        int threads = customers.size();
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                Customer customer = customers.get(i);
                String addressId = addressIds.get(i);
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    return mockMvc.perform(post("/api/orders")
                                    .header("Authorization", customer.token())
                                    .header("Idempotency-Key", "concurrent-" + UUID.randomUUID())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(orderBody(addressId)))
                            .andReturn().getResponse().getStatus();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get(30, TimeUnit.SECONDS));
            }

            assertThat(Collections.frequency(statuses, 201)).isEqualTo(3);
            assertThat(Collections.frequency(statuses, 409)).isEqualTo(2);
        } finally {
            executor.shutdownNow();
        }

        assertThat(stockReserved(productId)).isEqualTo(3);
        assertThat(orderCount()).isEqualTo(3);
        assertThat(stockMovementCount(productId, "RESERVE")).isEqualTo(3);
        assertThat(outboxCount("PENDING")).isEqualTo(6);
    }

    @Test
    void adminStockChangesAreRecordedAsAdjustments() throws Exception {
        String categoryId = createCategory("Estoque", adminToken()).get("id").asText();
        String productId = createProduct("SKU-ORD-7", "Produto", "10.00", 5, categoryId)
                .get("id").asText();

        updateProduct(productId, "SKU-ORD-7", "Produto", "10.00", 8, categoryId, true);
        updateProduct(productId, "SKU-ORD-7", "Produto", "10.00", 6, categoryId, true);

        List<Integer> adjustments = jdbcTemplate.queryForList(
                "SELECT quantity FROM stock_movements WHERE product_id = ? AND type = 'ADJUST'",
                Integer.class, UUID.fromString(productId));
        assertThat(adjustments).containsExactlyInAnyOrder(5, 3, -2);
    }

    @Test
    void emptyCartAndUnknownAddressAreRejected() throws Exception {
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());
        String categoryId = createCategory("Vazio", adminToken()).get("id").asText();
        String productId = createProduct("SKU-ORD-8", "Produto", "10.00", 1, categoryId)
                .get("id").asText();

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customer.token())
                        .header("Idempotency-Key", "empty-cart")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(addressId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Seu carrinho está vazio"));

        addToCart(customer.token(), productId, 1);
        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customer.token())
                        .header("Idempotency-Key", "unknown-address")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(UUID.randomUUID().toString())))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", customer.token())
                        .header("Idempotency-Key", "invalid-address")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    private org.springframework.test.web.servlet.ResultActions checkout(String token, String key,
                                                                        String addressId) throws Exception {
        return checkout(token, key, addressId, "sim_approve");
    }

    private org.springframework.test.web.servlet.ResultActions checkout(String token, String key,
                                                                        String addressId,
                                                                        String paymentToken)
            throws Exception {
        return mockMvc.perform(post("/api/orders")
                .header("Authorization", token)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderBody(addressId, paymentToken)));
    }

    private String orderBody(String addressId) throws Exception {
        return orderBody(addressId, "sim_approve");
    }

    private String orderBody(String addressId, String paymentToken) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "addressId", addressId,
                "paymentToken", paymentToken));
    }

    private Message receiveMessage(String queue) {
        Message message = rabbitTemplate.receive(queue, 5_000);
        assertThat(message).as("mensagem na fila %s", queue).isNotNull();
        return message;
    }

    private List<String> pendingRoutingKeys() {
        return jdbcTemplate.queryForList(
                "SELECT routing_key FROM outbox_events WHERE status = 'PENDING' ORDER BY routing_key",
                String.class);
    }

    private String orderStatus(String orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM orders WHERE id = ?", String.class, UUID.fromString(orderId));
    }

    private String paymentStatus(String orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM payments WHERE order_id = ?",
                String.class, UUID.fromString(orderId));
    }

    private int paymentCount(String orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM payments WHERE order_id = ?",
                Integer.class, UUID.fromString(orderId));
    }

    private int processedMessageCount(String consumer) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM processed_messages WHERE consumer = ?",
                Integer.class, consumer);
    }

    private int stockOnHand(String productId) {
        return jdbcTemplate.queryForObject(
                "SELECT stock_on_hand FROM products WHERE id = ?",
                Integer.class, UUID.fromString(productId));
    }

    private int stockReserved(String productId) {
        return jdbcTemplate.queryForObject(
                "SELECT stock_reserved FROM products WHERE id = ?", Integer.class, UUID.fromString(productId));
    }

    private int stockMovementCount(String productId, String type) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM stock_movements WHERE product_id = ? AND type = ?",
                Integer.class, UUID.fromString(productId), type);
    }

    private int cartItemCount(UUID userId) {
        return jdbcTemplate.queryForObject(
                "SELECT coalesce(sum(quantity), 0) FROM cart_items ci "
                        + "JOIN carts c ON c.id = ci.cart_id WHERE c.user_id = ?",
                Integer.class, userId);
    }

    private int orderCount() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM orders", Integer.class);
    }

    private int outboxCount(String status) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM outbox_events WHERE status = ?", Integer.class, status);
    }

    private void addToCart(String token, String productId, int quantity) throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "productId", productId,
                                "quantity", quantity))))
                .andExpect(status().isOk());
    }

    private String createAddress(String token) throws Exception {
        String body = mockMvc.perform(post("/api/users/me/addresses")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addressBody())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    private Map<String, Object> addressBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("label", "Casa");
        body.put("street", "Rua das Flores");
        body.put("number", "123");
        body.put("complement", "Apto 4");
        body.put("district", "Centro");
        body.put("city", "São Paulo");
        body.put("state", "SP");
        body.put("zipCode", "01000-000");
        body.put("isDefault", true);
        return body;
    }

    private JsonNode createCategory(String name, String token) throws Exception {
        String body = mockMvc.perform(post(ADMIN_CATEGORIES)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name,
                                "description", "Categoria " + name,
                                "active", true))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private JsonNode createProduct(String sku, String name, String price, int stock, String categoryId)
            throws Exception {
        String body = mockMvc.perform(post(ADMIN_PRODUCTS)
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody(sku, name, price, stock, categoryId, true)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private void updateProduct(String id, String sku, String name, String price, int stock,
                               String categoryId, boolean active) throws Exception {
        mockMvc.perform(put(ADMIN_PRODUCTS + "/" + id)
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody(sku, name, price, stock, categoryId, active)))
                .andExpect(status().isOk());
    }

    private String productBody(String sku, String name, String price, int stock, String categoryId,
                               boolean active) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sku", sku);
        body.put("name", name);
        body.put("description", "Produto de teste");
        body.put("price", price);
        body.put("stockOnHand", stock);
        body.put("categoryId", categoryId);
        body.put("active", active);
        body.put("featured", false);
        return objectMapper.writeValueAsString(body);
    }

    private Customer registerCustomer() throws Exception {
        String email = "order-" + UUID.randomUUID() + "@example.com";
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Cliente de pedidos",
                                "email", email,
                                "password", "senha123"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(body);
        return new Customer(
                "Bearer " + node.get("accessToken").asText(),
                UUID.fromString(node.get("user").get("id").asText()));
    }

    private String adminToken() {
        User user = new User(
                UUID.randomUUID(),
                "Admin de teste",
                "admin-" + UUID.randomUUID() + "@example.com",
                "hash",
                UserRole.ADMIN,
                true,
                Instant.now(),
                Instant.now());
        return "Bearer " + jwtService.generateAccessToken(user);
    }

    private record Customer(String token, UUID id) {
    }
}
