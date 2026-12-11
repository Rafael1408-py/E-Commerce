package com.portfolio.ecommerce.cart;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.ecommerce.security.JwtService;
import com.portfolio.ecommerce.support.IntegrationTestBase;
import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Integração do carrinho: autenticação, persistência, recálculo, estoque e isolamento entre usuários. */
class CartIntegrationTest extends IntegrationTestBase {

    private static final String ADMIN_CATEGORIES = "/api/admin/categories";
    private static final String ADMIN_PRODUCTS = "/api/admin/products";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.update("DELETE FROM cart_items");
        jdbcTemplate.update("DELETE FROM carts");
        jdbcTemplate.update("DELETE FROM product_images");
        jdbcTemplate.update("DELETE FROM products");
        jdbcTemplate.update("DELETE FROM categories");
    }

    @Test
    void cartRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + UUID.randomUUID() + "\",\"quantity\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void addUpdateRemoveAndClearRecalculateTotals() throws Exception {
        String categoryId = createCategory("Áudio", adminToken()).get("id").asText();
        String productId = createProduct("SKU-CART-1", "Fone", "100.00", 10, categoryId).get("id").asText();
        String customerToken = registerCustomer().token();

        mockMvc.perform(get("/api/cart").header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.subtotal").value(0));

        String added = mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(productId, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].productName").value("Fone"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].unitPrice").value(100.00))
                .andExpect(jsonPath("$.items[0].lineTotal").value(200.00))
                .andExpect(jsonPath("$.items[0].available").value(true))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.subtotal").value(200.00))
                .andExpect(jsonPath("$.total").value(200.00))
                .andReturn().getResponse().getContentAsString();

        String itemId = objectMapper.readTree(added).get("items").get(0).get("id").asText();

        // Adicionar de novo incrementa a quantidade do mesmo item.
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(productId, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.subtotal").value(300.00));

        mockMvc.perform(get("/api/cart").header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.totalItems").value(3));

        mockMvc.perform(put("/api/cart/items/" + itemId)
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(5))
                .andExpect(jsonPath("$.subtotal").value(500.00));

        mockMvc.perform(delete("/api/cart/items/" + itemId)
                        .header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.subtotal").value(0));

        // Limpar o carrinho também devolve o carrinho vazio.
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(productId, 1)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/cart").header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void priceAndStockAreRecalculatedOnEveryRead() throws Exception {
        String categoryId = createCategory("Casa", adminToken()).get("id").asText();
        String productId = createProduct("SKU-CART-2", "Luminária", "100.00", 2, categoryId)
                .get("id").asText();
        String customerToken = registerCustomer().token();

        String added = mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(productId, 2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(200.00))
                .andReturn().getResponse().getContentAsString();
        String itemId = objectMapper.readTree(added).get("items").get(0).get("id").asText();

        // O preço muda no catálogo; o carrinho passa a refletir o preço atual, sem guardar cópia.
        updateProduct(productId, "SKU-CART-2", "Luminária", "150.00", 2, categoryId, true);
        mockMvc.perform(get("/api/cart").header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].unitPrice").value(150.00))
                .andExpect(jsonPath("$.items[0].lineTotal").value(300.00))
                .andExpect(jsonPath("$.subtotal").value(300.00))
                .andExpect(jsonPath("$.items[0].available").value(true));

        // O estoque diminui: a quantidade atual fica acima do disponível e o item é sinalizado.
        updateProduct(productId, "SKU-CART-2", "Luminária", "150.00", 1, categoryId, true);
        mockMvc.perform(get("/api/cart").header("Authorization", customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].availableStock").value(1))
                .andExpect(jsonPath("$.items[0].available").value(false));

        // Não é possível aumentar para uma quantidade sem estoque.
        mockMvc.perform(put("/api/cart/items/" + itemId)
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":2}"))
                .andExpect(status().isConflict());

        // Ajustar para o estoque atual é permitido.
        mockMvc.perform(put("/api/cart/items/" + itemId)
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].available").value(true));

        // Produto desativado não pode ser alterado nem adicionado.
        updateProduct(productId, "SKU-CART-2", "Luminária", "150.00", 1, categoryId, false);
        mockMvc.perform(put("/api/cart/items/" + itemId)
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(productId, 1)))
                .andExpect(status().isConflict());
    }

    @Test
    void cartIsIsolatedPerUser() throws Exception {
        String categoryId = createCategory("Acessórios", adminToken()).get("id").asText();
        String productId = createProduct("SKU-CART-3", "Cabo", "25.00", 10, categoryId)
                .get("id").asText();
        Customer owner = registerCustomer();
        Customer other = registerCustomer();

        String added = mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", owner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(productId, 1)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String itemId = objectMapper.readTree(added).get("items").get(0).get("id").asText();

        mockMvc.perform(get("/api/cart").header("Authorization", other.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        mockMvc.perform(put("/api/cart/items/" + itemId)
                        .header("Authorization", other.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":2}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/cart/items/" + itemId).header("Authorization", other.token()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/cart").header("Authorization", owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(1));
    }

    @Test
    void productDeletionRemovesCartItem() throws Exception {
        String categoryId = createCategory("Escritório", adminToken()).get("id").asText();
        String productId = createProduct("SKU-CART-4", "Caneta", "5.00", 10, categoryId)
                .get("id").asText();
        Customer customer = registerCustomer();

        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(productId, 2)))
                .andExpect(status().isOk());

        mockMvc.perform(delete(ADMIN_PRODUCTS + "/" + productId).header("Authorization", adminToken()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/cart").header("Authorization", customer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void invalidQuantityAndUnknownProductAreRejected() throws Exception {
        String categoryId = createCategory("Teste", adminToken()).get("id").asText();
        String productId = createProduct("SKU-CART-5", "Produto", "10.00", 1, categoryId)
                .get("id").asText();
        String customerToken = registerCustomer().token();

        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(productId, 0)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(UUID.randomUUID().toString(), 1)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addItemBody(productId, 2)))
                .andExpect(status().isConflict());
    }

    private String addItemBody(String productId, int quantity) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "productId", productId,
                "quantity", quantity));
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
        String email = "cart-" + UUID.randomUUID() + "@example.com";
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Cliente do carrinho",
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
