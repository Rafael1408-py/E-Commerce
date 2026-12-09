package com.portfolio.ecommerce.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.ecommerce.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Teste de integração do fluxo de autenticação: cadastro, login, refresh, logout e rotas protegidas. */
class AuthIntegrationTest extends IntegrationTestBase {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String BASE = "/api/auth";

    @Test
    void registerThenLoginReturnsTokensAndUser() throws Exception {
        // Cadastro
        ResultActions register = mockMvc.perform(post(BASE + "/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ana Silva\",\"email\":\"ana@example.com\",\"password\":\"Minhasenha123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.email").value("ana@example.com"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.name").value("Ana Silva"));

        String accessToken = accessTokenDe(register);

        // Login com as mesmas credenciais
        mockMvc.perform(post(BASE + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@example.com\",\"password\":\"Minhasenha123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("ana@example.com"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"));

        // Rota protegida acessível com o token do cadastro
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@example.com"));

        // Rota protegida sem token é rejeitada
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());

        // Rota protegida com token inválido é rejeitada
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer token-invalido"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerDuplicateEmailReturns409() throws Exception {
        cadastrar("Ana", "dup@example.com", "senha123");

        mockMvc.perform(post(BASE + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectToJson(new RegisterRequestDto("Ana", "dup@example.com", "senha123"))))
                .andExpect(status().isConflict());
    }

    @Test
    void loginWithWrongPasswordReturns404() throws Exception {
        cadastrar("Bob", "bob@example.com", "senhaCorreta");

        mockMvc.perform(post(BASE + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bob@example.com\",\"password\":\"senhaErrada\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void refreshWithInvalidTokenReturns404() throws Exception {
        mockMvc.perform(post(BASE + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"refresh-invalido\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void logoutRevokesAccessAndRefreshTokens() throws Exception {
        ResultActions register = mockMvc.perform(post(BASE + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Carlos\",\"email\":\"logout@example.com\",\"password\":\"senha123\"}"))
                .andExpect(status().isCreated());

        JsonNode body = objectMapper.readTree(register.andReturn().getResponse().getContentAsString());
        String accessToken = body.get("accessToken").asText();
        String refreshToken = body.get("refreshToken").asText();

        mockMvc.perform(post(BASE + "/logout")
                        .header("Authorization", "Bearer " + accessToken)
                        .header("X-Refresh-Token", refreshToken))
                .andExpect(status().isNoContent());

        // O access token vai para a denylist e deixa de autenticar.
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        // O refresh token é apagado do Redis.
        mockMvc.perform(post(BASE + "/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isNotFound());
    }

    private void cadastrar(String name, String email, String password) throws Exception {
        mockMvc.perform(post(BASE + "/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectToJson(new RegisterRequestDto(name, email, password))))
                .andExpect(status().isCreated());
    }

    private String accessTokenDe(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(body);
        return node.get("accessToken").asText();
    }

    private String objectToJson(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }

    /** DTO auxiliar para serializar o cadastro no teste de duplicidade. */
    public record RegisterRequestDto(String name, String email, String password) {
    }
}
