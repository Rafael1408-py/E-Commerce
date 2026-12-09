package com.portfolio.ecommerce.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.ecommerce.config.CacheConfig;
import com.portfolio.ecommerce.security.JwtService;
import com.portfolio.ecommerce.support.IntegrationTestBase;
import com.portfolio.ecommerce.user.entity.User;
import com.portfolio.ecommerce.user.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Integração do catálogo: CRUD administrativo, busca/filtros, cache Redis, imagens e autorização. */
class CatalogIntegrationTest extends IntegrationTestBase {

    private static final String ADMIN_CATEGORIES = "/api/admin/categories";
    private static final String ADMIN_PRODUCTS = "/api/admin/products";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JwtService jwtService;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetCatalog() {
        for (String cacheName : List.of(CacheConfig.PRODUCTS, CacheConfig.FEATURED_PRODUCTS, CacheConfig.CATEGORIES)) {
            var cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.clear();
            }
        }
        jdbcTemplate.update("DELETE FROM product_images");
        jdbcTemplate.update("DELETE FROM products");
        jdbcTemplate.update("DELETE FROM categories");
    }

    @Test
    void adminCreatesCatalogAndPublicCanSearchAndFilter() throws Exception {
        JsonNode category = createCategory("Eletrônicos", adminToken());
        String categoryId = category.get("id").asText();

        createProduct(Map.of(
                "sku", "SKU-1",
                "name", "Fone Bluetooth",
                "description", "Fone sem fio com cancelamento de ruído",
                "price", "199.90",
                "stockOnHand", 10,
                "categoryId", categoryId,
                "active", true,
                "featured", true), adminToken());

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].slug").value("eletronicos"));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Fone Bluetooth"))
                .andExpect(jsonPath("$.content[0].categorySlug").value("eletronicos"));

        mockMvc.perform(get("/api/products/fone-bluetooth"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fone Bluetooth"))
                .andExpect(jsonPath("$.availableStock").value(10))
                .andExpect(jsonPath("$.category.name").value("Eletrônicos"));

        mockMvc.perform(get("/api/products").param("q", "bluetooth"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/products").param("q", "inexistente"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/products")
                        .param("category", "eletronicos")
                        .param("minPrice", "100")
                        .param("maxPrice", "300")
                        .param("featured", "true")
                        .param("sort", "price-desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].price").value(199.90));

        mockMvc.perform(get("/api/products").param("minPrice", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/products/featured"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].slug").value("fone-bluetooth"));
    }

    @Test
    void cachesAreInvalidatedWhenProductsAndCategoriesChange() throws Exception {
        String categoryId = createCategory("Áudio", adminToken()).get("id").asText();
        JsonNode product = createProduct(Map.of(
                "sku", "SKU-CACHE",
                "name", "Headset",
                "description", "Headset gamer",
                "price", "350.00",
                "stockOnHand", 5,
                "categoryId", categoryId,
                "active", true,
                "featured", true), adminToken());
        String productId = product.get("id").asText();

        // Popula os três caches.
        mockMvc.perform(get("/api/products/headset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Headset"));
        mockMvc.perform(get("/api/products/featured")).andExpect(status().isOk());
        mockMvc.perform(get("/api/categories")).andExpect(status().isOk());
        assertThat(cacheManager.getCache(CacheConfig.PRODUCTS).get("headset")).isNotNull();
        assertThat(cacheManager.getCache(CacheConfig.FEATURED_PRODUCTS).get("home")).isNotNull();
        assertThat(cacheManager.getCache(CacheConfig.CATEGORIES).get("active")).isNotNull();

        // Segunda leitura: agora os três valores vêm do Redis (prova a desserialização JSON).
        mockMvc.perform(get("/api/products/headset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Headset"));
        mockMvc.perform(get("/api/products/featured"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Headset"));
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Áudio"));

        // Atualiza o produto: o cache de produto e de destaques deve ser invalidado.
        updateProduct(productId, Map.of(
                "sku", "SKU-CACHE",
                "name", "Headset Pro",
                "description", "Headset gamer atualizado",
                "price", "399.00",
                "stockOnHand", 5,
                "categoryId", categoryId,
                "active", true,
                "featured", true), adminToken());
        assertThat(cacheManager.getCache(CacheConfig.PRODUCTS).get("headset")).isNull();
        assertThat(cacheManager.getCache(CacheConfig.FEATURED_PRODUCTS).get("home")).isNull();

        // O slug é imutável após a criação (links públicos continuam válidos).
        mockMvc.perform(get("/api/products/headset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Headset Pro"))
                .andExpect(jsonPath("$.slug").value("headset"));

        // Atualiza a categoria: o cache de categorias e o de produto (que carrega o nome da categoria) são invalidados.
        updateCategory(categoryId, "Áudio e Vídeo", adminToken());
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Áudio e Vídeo"));
        mockMvc.perform(get("/api/products/headset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category.name").value("Áudio e Vídeo"));
    }

    @Test
    void adminEndpointsRequireAdminRole() throws Exception {
        mockMvc.perform(post(ADMIN_CATEGORIES)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sem token\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post(ADMIN_CATEGORIES)
                        .header("Authorization", customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cliente\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(ADMIN_PRODUCTS)
                        .header("Authorization", customerToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicateSkuReturnsConflict() throws Exception {
        String categoryId = createCategory("Casa", adminToken()).get("id").asText();
        Map<String, Object> product = Map.of(
                "sku", "SKU-DUP",
                "name", "Luminária",
                "price", "80.00",
                "stockOnHand", 3,
                "categoryId", categoryId);
        createProduct(product, adminToken());

        mockMvc.perform(post(ADMIN_PRODUCTS)
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(product)))
                .andExpect(status().isConflict());
    }

    @Test
    void imageUploadIsValidatedStoredAndRemoved() throws Exception {
        String categoryId = createCategory("Decoração", adminToken()).get("id").asText();
        String productId = createProduct(Map.of(
                "sku", "SKU-IMG",
                "name", "Vaso",
                "price", "45.00",
                "stockOnHand", 2,
                "categoryId", categoryId), adminToken()).get("id").asText();

        MockMultipartFile png = new MockMultipartFile(
                "file", "vaso.png", "image/png", pngBytes());

        String body = mockMvc.perform(multipart(ADMIN_PRODUCTS + "/" + productId + "/images")
                        .file(png)
                        .param("altText", "Vaso de cerâmica")
                        .header("Authorization", adminToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String imageUrl = objectMapper.readTree(body).get("url").asText();
        String imageId = objectMapper.readTree(body).get("id").asText();

        mockMvc.perform(get(imageUrl))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/products/vaso"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images.length()").value(1))
                .andExpect(jsonPath("$.images[0].altText").value("Vaso de cerâmica"));

        // Arquivo que não é imagem é rejeitado com 400.
        MockMultipartFile text = new MockMultipartFile(
                "file", "nota.txt", "text/plain", "não sou imagem".getBytes());
        mockMvc.perform(multipart(ADMIN_PRODUCTS + "/" + productId + "/images")
                        .file(text)
                        .header("Authorization", adminToken()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete(ADMIN_PRODUCTS + "/" + productId + "/images/" + imageId)
                        .header("Authorization", adminToken()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products/vaso"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images.length()").value(0));

        mockMvc.perform(get(imageUrl))
                .andExpect(status().isNotFound());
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

    private void updateCategory(String id, String name, String token) throws Exception {
        mockMvc.perform(put(ADMIN_CATEGORIES + "/" + id)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name,
                                "active", true))))
                .andExpect(status().isOk());
    }

    private JsonNode createProduct(Map<String, ?> payload, String token) throws Exception {
        ResultActions result = mockMvc.perform(post(ADMIN_PRODUCTS)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(withDefaults(payload))))
                .andExpect(status().isCreated());
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private void updateProduct(String id, Map<String, ?> payload, String token) throws Exception {
        mockMvc.perform(put(ADMIN_PRODUCTS + "/" + id)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(withDefaults(payload))))
                .andExpect(status().isOk());
    }

    /** Preenche os campos opcionais ausentes com defaults explícitos. */
    private static Map<String, Object> withDefaults(Map<String, ?> payload) {
        Map<String, Object> body = new LinkedHashMap<>(payload);
        body.putIfAbsent("description", "");
        body.putIfAbsent("active", true);
        body.putIfAbsent("featured", false);
        return body;
    }

    private String adminToken() {
        return token(UserRole.ADMIN);
    }

    private String customerToken() {
        return token(UserRole.CUSTOMER);
    }

    private String token(UserRole role) {
        User user = new User(
                UUID.randomUUID(),
                "Usuário de teste",
                "test-" + UUID.randomUUID() + "@example.com",
                "hash",
                role,
                true,
                Instant.now(),
                Instant.now());
        return "Bearer " + jwtService.generateAccessToken(user);
    }

    private static byte[] pngBytes() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
