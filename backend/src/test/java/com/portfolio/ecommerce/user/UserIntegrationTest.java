package com.portfolio.ecommerce.user;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.ecommerce.auth.dto.RegisterRequest;
import com.portfolio.ecommerce.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Teste de integração de usuários: perfil, senha e endereços (autenticado). */
class UserIntegrationTest extends IntegrationTestBase {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void perfilESenha() throws Exception {
        String accessToken = cadastrarEFazerLogin("Carol", "carol@example.com", "senha123");

        // Perfil
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("carol@example.com"))
                .andExpect(jsonPath("$.name").value("Carol"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        // Atualizar perfil
        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Carol Atualizada\",\"email\":\"carol@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Carol Atualizada"));

        // Trocar senha (senha atual errada → 409)
        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"errada\",\"newPassword\":\"novaSenha456\"}"))
                .andExpect(status().isConflict());

        // Trocar senha (ok)
        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"senha123\",\"newPassword\":\"novaSenha456\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void enderecosCRUD() throws Exception {
        String accessToken = cadastrarEFazerLogin("Daniel", "daniel@example.com", "senha123");

        // Criar endereço
        ResultActions create = mockMvc.perform(post("/api/users/me/addresses")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Casa\",\"street\":\"Rua das Flores\",\"number\":\"123\",\"complement\":\"Apto 10\",\"district\":\"Centro\",\"city\":\"São Paulo\",\"state\":\"SP\",\"zipCode\":\"01234-567\",\"isDefault\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.label").value("Casa"))
                .andExpect(jsonPath("$.isDefault").value(true));

        JsonNode node = objectMapper.readTree(create.andReturn().getResponse().getContentAsString());
        String addressId = node.get("id").asText();

        // Listar endereços
        mockMvc.perform(get("/api/users/me/addresses")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(addressId))
                .andExpect(jsonPath("$[0].city").value("São Paulo"));

        // Atualizar endereço
        mockMvc.perform(put("/api/users/me/addresses/" + addressId)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Trabalho\",\"street\":\"Av. Paulista\",\"number\":\"1000\",\"complement\":\"\",\"district\":\"Bela Vista\",\"city\":\"São Paulo\",\"state\":\"SP\",\"zipCode\":\"01310-100\",\"isDefault\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("Trabalho"));

        // Definir outro endereço como padrão
        mockMvc.perform(post("/api/users/me/addresses")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Férias\",\"street\":\"Rua da Praia\",\"number\":\"1\",\"complement\":\"\",\"district\":\"Beira Mar\",\"city\":\"Santos\",\"state\":\"SP\",\"zipCode\":\"11010-000\",\"isDefault\":false}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/users/me/addresses/" + addressId + "/default")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNoContent());

        // Deletar endereço
        mockMvc.perform(delete("/api/users/me/addresses/" + addressId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNoContent());

        // Endereço deletado não aparece mais
        mockMvc.perform(get("/api/users/me/addresses")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    private String cadastrarEFazerLogin(String name, String email, String password) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectToJson(new RegisterRequest(name, email, password))))
                .andExpect(status().isCreated());

        var login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode node = objectMapper.readTree(login.getResponse().getContentAsString());
        return node.get("accessToken").asText();
    }

    private String objectToJson(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }
}
