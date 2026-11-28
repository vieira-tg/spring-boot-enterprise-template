package com.example.enterprise.produto;

import com.example.enterprise.suporte.TesteIntegracaoBase;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração do controller de produtos e do isolamento por tenant.
 */
class ProdutoControllerIT extends TesteIntegracaoBase {

    @Test
    @DisplayName("ADMIN cria produto e USUARIO pode consultar no mesmo tenant")
    void deveCriarEConsultarProduto() throws Exception {
        String tokenAdmin = login("admin@alfa.exemplo.com", "Senha@123");
        String tokenUsuario = login("usuario@alfa.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();
        String nome = "Produto " + sufixo;

        Long id = criarProduto(tokenAdmin, nome, "SKU-" + sufixo, new BigDecimal("199.90"));

        mockMvc.perform(get("/api/v1/produtos")
                        .param("sku", "SKU-" + sufixo)
                        .header("Authorization", bearer(tokenUsuario)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo", hasSize(1)))
                .andExpect(jsonPath("$.conteudo[0].nome").value(nome))
                .andExpect(jsonPath("$.conteudo[0].preco").value(199.90));

        mockMvc.perform(get("/api/v1/produtos/{id}", id).header("Authorization", bearer(tokenUsuario)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    @DisplayName("produto do tenant Alfa não é visível para o tenant Beta")
    void deveIsolarProdutosEntreTenants() throws Exception {
        String tokenAlfa = login("admin@alfa.exemplo.com", "Senha@123");
        String tokenBeta = login("admin@beta.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();

        Long id = criarProduto(tokenAlfa, "Produto Isolado " + sufixo, "ISO-" + sufixo, new BigDecimal("50.00"));

        mockMvc.perform(get("/api/v1/produtos/{id}", id).header("Authorization", bearer(tokenBeta)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/produtos")
                        .param("sku", "ISO-" + sufixo)
                        .header("Authorization", bearer(tokenBeta)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo", hasSize(0)));
    }

    @Test
    @DisplayName("perfil USUARIO não pode criar produto")
    void deveNegarCriacaoParaPerfilUsuario() throws Exception {
        String token = login("usuario@beta.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", "Produto Proibido",
                "descricao", "Teste de autorização",
                "preco", 10.00,
                "sku", "PRO-" + sufixo,
                "ativo", true
        ));

        mockMvc.perform(post("/api/v1/produtos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    private Long criarProduto(String token, String nome, String sku, BigDecimal preco) throws Exception {
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", nome,
                "descricao", "Produto de teste",
                "preco", preco,
                "sku", sku,
                "ativo", true
        ));

        MvcResult resultado = mockMvc.perform(post("/api/v1/produtos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return json.get("id").asLong();
    }

    private String sufixoUnico() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
