package com.example.enterprise.cliente;

import com.example.enterprise.suporte.TesteIntegracaoBase;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração do controller de clientes, incluindo isolamento entre tenants.
 */
class ClienteControllerIT extends TesteIntegracaoBase {

    @Test
    @DisplayName("ADMIN cria, lista, busca, atualiza e exclui cliente")
    void deveExecutarFluxoCompletoDeCliente() throws Exception {
        String token = login("admin@alfa.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();
        String nome = "Cliente Fluxo " + sufixo;

        Long id = criarCliente(token, nome, "fluxo-" + sufixo + "@exemplo.com", "DOC" + sufixo);

        mockMvc.perform(get("/api/v1/clientes")
                        .param("nome", "Fluxo " + sufixo)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo", hasSize(1)))
                .andExpect(jsonPath("$.conteudo[0].nome").value(nome))
                .andExpect(jsonPath("$.totalElementos").value(1));

        mockMvc.perform(get("/api/v1/clientes/{id}", id).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        String atualizado = objectMapper.writeValueAsString(Map.of(
                "nome", nome + " Atualizado",
                "email", "fluxo-" + sufixo + "@exemplo.com",
                "documento", "DOC" + sufixo,
                "ativo", false
        ));

        mockMvc.perform(put("/api/v1/clientes/{id}", id)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(atualizado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value(nome + " Atualizado"))
                .andExpect(jsonPath("$.ativo").value(false));

        mockMvc.perform(delete("/api/v1/clientes/{id}", id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/clientes/{id}", id).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    @Test
    @DisplayName("cliente do tenant A não é visível, alterável nem excluível pelo tenant B")
    void deveIsolarClientesEntreTenants() throws Exception {
        String tokenAlfa = login("admin@alfa.exemplo.com", "Senha@123");
        String tokenBeta = login("admin@beta.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();
        String nome = "Cliente Isolado " + sufixo;

        Long id = criarCliente(tokenAlfa, nome, "isolado-" + sufixo + "@exemplo.com", "ISO" + sufixo);

        // Leitura direta no tenant B deve resultar em 404.
        mockMvc.perform(get("/api/v1/clientes/{id}", id).header("Authorization", bearer(tokenBeta)))
                .andExpect(status().isNotFound());

        // Listagem do tenant B não deve conter o cliente do tenant A.
        mockMvc.perform(get("/api/v1/clientes")
                        .param("nome", nome)
                        .header("Authorization", bearer(tokenBeta)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo", hasSize(0)));

        // Atualização no tenant B não pode atingir o registro do tenant A.
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", "Tentativa Beta",
                "email", "beta-" + sufixo + "@exemplo.com",
                "documento", "BETA" + sufixo,
                "ativo", true
        ));
        mockMvc.perform(put("/api/v1/clientes/{id}", id)
                        .header("Authorization", bearer(tokenBeta))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isNotFound());

        // Exclusão no tenant B também deve falhar como inexistente.
        mockMvc.perform(delete("/api/v1/clientes/{id}", id).header("Authorization", bearer(tokenBeta)))
                .andExpect(status().isNotFound());

        // O registro original continua intacto no tenant A.
        mockMvc.perform(get("/api/v1/clientes/{id}", id).header("Authorization", bearer(tokenAlfa)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value(nome));
    }

    @Test
    @DisplayName("perfil USUARIO não pode criar cliente")
    void deveNegarEscritaParaPerfilUsuario() throws Exception {
        String token = login("usuario@alfa.exemplo.com", "Senha@123");
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", "Cliente Proibido",
                "email", "proibido-" + sufixoUnico() + "@exemplo.com",
                "documento", "PRO" + sufixoUnico(),
                "ativo", true
        ));

        mockMvc.perform(post("/api/v1/clientes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    @Test
    @DisplayName("payload inválido devolve 400 com lista de campos")
    void deveValidarPayloadDeCliente() throws Exception {
        String token = login("admin@alfa.exemplo.com", "Senha@123");
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", "",
                "email", "email-invalido",
                "documento", "",
                "ativo", true
        ));

        mockMvc.perform(post("/api/v1/clientes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros", hasSize(3)));
    }

    @Test
    @DisplayName("ordenação fora da allowlist devolve 400")
    void deveRejeitarOrdenacaoNaoPermitida() throws Exception {
        String token = login("admin@alfa.exemplo.com", "Senha@123");

        mockMvc.perform(get("/api/v1/clientes")
                        .param("sort", "tenantId")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Ordenação não permitida")));
    }

    private Long criarCliente(String token, String nome, String email, String documento) throws Exception {
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", nome,
                "email", email,
                "documento", documento,
                "ativo", true
        ));

        MvcResult resultado = mockMvc.perform(post("/api/v1/clientes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/clientes/")))
                .andReturn();

        JsonNode json = objectMapper.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return json.get("id").asLong();
    }

    private String sufixoUnico() {
        return java.util.UUID.randomUUID().toString().substring(0, 8);
    }
}
