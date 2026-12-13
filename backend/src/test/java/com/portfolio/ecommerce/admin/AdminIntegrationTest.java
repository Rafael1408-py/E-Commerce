package com.portfolio.ecommerce.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.ecommerce.config.CacheConfig;
import com.portfolio.ecommerce.security.JwtService;
import com.portfolio.ecommerce.support.IntegrationTestBase;
import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.entity.UserRole;
import com.portfolio.ecommerce.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Integração do painel: dashboard, usuários, pedidos e autorização por papel. */
class AdminIntegrationTest extends IntegrationTestBase {

    private static final String ADMIN_CATEGORIES = "/api/admin/categories";
    private static final String ADMIN_PRODUCTS = "/api/admin/products";
    private static final String ADMIN_DASHBOARD = "/api/admin/dashboard";
    private static final String ADMIN_USERS = "/api/admin/users";
    private static final String ADMIN_ORDERS = "/api/admin/orders";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void resetDatabase() {
        var dashboard = cacheManager.getCache(CacheConfig.DASHBOARD);
        if (dashboard != null) {
            dashboard.clear();
        }
        jdbcTemplate.update("DELETE FROM payments");
        jdbcTemplate.update("DELETE FROM processed_messages");
        jdbcTemplate.update("DELETE FROM order_status_history");
        jdbcTemplate.update("DELETE FROM order_items");
        jdbcTemplate.update("DELETE FROM stock_movements");
        jdbcTemplate.update("DELETE FROM orders");
        jdbcTemplate.update("DELETE FROM outbox_events");
        jdbcTemplate.update("DELETE FROM cart_items");
        jdbcTemplate.update("DELETE FROM carts");
        jdbcTemplate.update("DELETE FROM addresses");
        jdbcTemplate.update("DELETE FROM product_images");
        jdbcTemplate.update("DELETE FROM products");
        jdbcTemplate.update("DELETE FROM categories");
        jdbcTemplate.update("DELETE FROM users");
    }

    @Test
    void dashboardAggregatesPaidRevenueAndRestrictsAccess() throws Exception {
        String categoryId = createCategory("Dashboard", adminToken()).get("id").asText();
        String productId = createProduct("SKU-DASH-1", "Fone Dashboard", "100.00", 5, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());

        addToCart(customer.token(), productId, 2);
        String paidOrderId = checkout(customer.token(), "dash-paid", addressId);
        jdbcTemplate.update("UPDATE orders SET status = 'PAID' WHERE id = ?",
                UUID.fromString(paidOrderId));

        addToCart(customer.token(), productId, 1);
        checkout(customer.token(), "dash-pending", addressId);

        mockMvc.perform(get(ADMIN_DASHBOARD).param("days", "30")
                        .header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodDays").value(30))
                .andExpect(jsonPath("$.totalOrders").value(2))
                .andExpect(jsonPath("$.paidOrders").value(1))
                .andExpect(jsonPath("$.totalRevenue").value(200.00))
                .andExpect(jsonPath("$.averageTicket").value(200.00))
                .andExpect(jsonPath("$.ordersByStatus.length()").value(6))
                .andExpect(jsonPath("$.ordersByStatus[0].status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.ordersByStatus[0].count").value(1))
                .andExpect(jsonPath("$.ordersByStatus[1].status").value("PAID"))
                .andExpect(jsonPath("$.ordersByStatus[1].count").value(1))
                .andExpect(jsonPath("$.revenueByDay.length()").value(1))
                .andExpect(jsonPath("$.revenueByDay[0].revenue").value(200.00))
                .andExpect(jsonPath("$.topProducts[0].productName").value("Fone Dashboard"))
                .andExpect(jsonPath("$.topProducts[0].quantity").value(2))
                .andExpect(jsonPath("$.recentOrders.length()").value(2));

        // O cache do dashboard é populado e reutilizado na segunda chamada.
        assertThat(cacheManager.getCache(CacheConfig.DASHBOARD).get(30)).isNotNull();

        mockMvc.perform(get(ADMIN_DASHBOARD).header("Authorization", customer.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(ADMIN_DASHBOARD))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminListsUsersAndChangesRoleAndStatus() throws Exception {
        Customer customer = registerCustomer();

        mockMvc.perform(get(ADMIN_USERS)
                        .param("q", customer.email())
                        .header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(customer.email()))
                .andExpect(jsonPath("$.content[0].role").value("CUSTOMER"))
                .andExpect(jsonPath("$.content[0].enabled").value(true));

        mockMvc.perform(patch(ADMIN_USERS + "/" + customer.id())
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(patch(ADMIN_USERS + "/" + customer.id())
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(get(ADMIN_USERS)
                        .param("role", "ADMIN")
                        .param("enabled", "false")
                        .header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(customer.id().toString()));

        // Um admin não pode remover o próprio acesso nem desativar a própria conta.
        User persistedAdmin = userRepository.save(new User(
                null,
                "Admin persistido",
                "admin-" + UUID.randomUUID() + "@example.com",
                "hash",
                UserRole.ADMIN,
                true,
                Instant.now(),
                Instant.now()));
        String selfToken = "Bearer " + jwtService.generateAccessToken(persistedAdmin);

        mockMvc.perform(patch(ADMIN_USERS + "/" + persistedAdmin.getId())
                        .header("Authorization", selfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "CUSTOMER"))))
                .andExpect(status().isConflict());

        mockMvc.perform(patch(ADMIN_USERS + "/" + persistedAdmin.getId())
                        .header("Authorization", selfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", false))))
                .andExpect(status().isConflict());

        mockMvc.perform(patch(ADMIN_USERS + "/" + UUID.randomUUID())
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", true))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get(ADMIN_USERS).header("Authorization", customer.token()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminFiltersOrdersCancelsAndAdvancesFulfillment() throws Exception {
        String categoryId = createCategory("Pedidos admin", adminToken()).get("id").asText();
        String productId = createProduct("SKU-ADMIN-1", "Cadeira", "300.00", 5, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();
        String addressId = createAddress(customer.token());

        addToCart(customer.token(), productId, 2);
        String orderId = checkout(customer.token(), "admin-cancel", addressId);
        String orderNumber = orderNumber(orderId);

        mockMvc.perform(get(ADMIN_ORDERS)
                        .param("q", orderNumber)
                        .param("status", "PENDING_PAYMENT")
                        .param("from", LocalDate.now().toString())
                        .header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].customerEmail").value(customer.email()))
                .andExpect(jsonPath("$.content[0].orderNumber").value(orderNumber));

        mockMvc.perform(get(ADMIN_ORDERS)
                        .param("q", orderNumber)
                        .param("from", LocalDate.now().plusDays(1).toString())
                        .header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get(ADMIN_ORDERS + "/" + orderId)
                        .header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value(customer.name()))
                .andExpect(jsonPath("$.order.id").value(orderId))
                .andExpect(jsonPath("$.order.items.length()").value(1));

        // PENDING_PAYMENT não pode ir direto para SHIPPED.
        mockMvc.perform(patch(ADMIN_ORDERS + "/" + orderId + "/status")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "SHIPPED"))))
                .andExpect(status().isConflict());

        mockMvc.perform(patch(ADMIN_ORDERS + "/" + orderId + "/status")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "CANCELLED",
                                "reason", "Suspeita de fraude"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("CANCELLED"))
                .andExpect(jsonPath("$.order.statusHistory[1].reason").value("Suspeita de fraude"));

        assertThat(stockReserved(productId)).isZero();
        assertThat(stockMovementCount(productId, "RELEASE")).isEqualTo(1);

        // Segundo pedido pago: o admin envia e depois entrega.
        addToCart(customer.token(), productId, 1);
        String paidOrderId = checkout(customer.token(), "admin-fulfill", addressId);
        jdbcTemplate.update("UPDATE orders SET status = 'PAID' WHERE id = ?",
                UUID.fromString(paidOrderId));

        mockMvc.perform(patch(ADMIN_ORDERS + "/" + paidOrderId + "/status")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "SHIPPED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("SHIPPED"));

        mockMvc.perform(patch(ADMIN_ORDERS + "/" + paidOrderId + "/status")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "DELIVERED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("DELIVERED"));

        mockMvc.perform(patch(ADMIN_ORDERS + "/" + paidOrderId + "/status")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "CANCELLED"))))
                .andExpect(status().isConflict());

        mockMvc.perform(patch(ADMIN_ORDERS + "/" + orderId + "/status")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "PAID"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(ADMIN_ORDERS).header("Authorization", customer.token()))
                .andExpect(status().isForbidden());
    }

    private String orderNumber(String orderId) {
        return jdbcTemplate.queryForObject(
                "SELECT order_number FROM orders WHERE id = ?",
                String.class, UUID.fromString(orderId));
    }

    private int stockReserved(String productId) {
        return jdbcTemplate.queryForObject(
                "SELECT stock_reserved FROM products WHERE id = ?",
                Integer.class, UUID.fromString(productId));
    }

    private int stockMovementCount(String productId, String type) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM stock_movements WHERE product_id = ? AND type = ?",
                Integer.class, UUID.fromString(productId), type);
    }

    private String checkout(String token, String key, String addressId) throws Exception {
        String body = mockMvc.perform(post("/api/orders")
                        .header("Authorization", token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "addressId", addressId,
                                "paymentToken", "sim_approve"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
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
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sku", sku,
                                "name", name,
                                "description", "Produto de teste",
                                "price", new BigDecimal(price),
                                "stockOnHand", stock,
                                "categoryId", categoryId,
                                "active", true,
                                "featured", false))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private Customer registerCustomer() throws Exception {
        String email = "admin-" + UUID.randomUUID() + "@example.com";
        String name = "Cliente do admin";
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name,
                                "email", email,
                                "password", "senha123"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(body);
        return new Customer(
                "Bearer " + node.get("accessToken").asText(),
                UUID.fromString(node.get("user").get("id").asText()),
                email,
                name);
    }

    private String adminToken() {
        User user = new User(
                UUID.randomUUID(),
                "Admin de teste",
                "admin-token-" + UUID.randomUUID() + "@example.com",
                "hash",
                UserRole.ADMIN,
                true,
                Instant.now(),
                Instant.now());
        return "Bearer " + jwtService.generateAccessToken(user);
    }

    private record Customer(String token, UUID id, String email, String name) {
    }
}
