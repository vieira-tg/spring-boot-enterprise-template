package com.example.enterprise.pedido;

import com.example.enterprise.suporte.TesteIntegracaoBase;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração de pedidos: cálculo, regras, autorização e isolamento por tenant.
 */
class PedidoControllerIT extends TesteIntegracaoBase {

    @Test
    @DisplayName("USUARIO cria pedido e o servidor calcula o total")
    void deveCriarPedidoComTotalCalculado() throws Exception {
        String tokenAdmin = login("admin@alfa.exemplo.com", "Senha@123");
        String tokenUsuario = login("usuario@alfa.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();

        Long clienteId = criarCliente(tokenAdmin, "Cliente Pedido " + sufixo);
        Long produtoA = criarProduto(tokenAdmin, "SKU-A-" + sufixo, new BigDecimal("10.00"), true);
        Long produtoB = criarProduto(tokenAdmin, "SKU-B-" + sufixo, new BigDecimal("25.50"), true);

        JsonNode pedido = criarPedido(tokenUsuario, clienteId, List.of(
                Map.of("produtoId", produtoA, "quantidade", 2),
                Map.of("produtoId", produtoB, "quantidade", 1)
        ));

        long pedidoId = pedido.get("id").asLong();
        org.assertj.core.api.Assertions.assertThat(pedido.get("valorTotal").decimalValue())
                .isEqualByComparingTo("45.50");
        org.assertj.core.api.Assertions.assertThat(pedido.get("status").asText()).isEqualTo("ABERTO");
        org.assertj.core.api.Assertions.assertThat(pedido.get("itens")).hasSize(2);

        mockMvc.perform(get("/api/v1/pedidos")
                        .param("status", "ABERTO")
                        .param("clienteId", String.valueOf(clienteId))
                        .header("Authorization", bearer(tokenUsuario)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo", hasSize(1)))
                .andExpect(jsonPath("$.conteudo[0].id").value(pedidoId));

        mockMvc.perform(get("/api/v1/pedidos/{id}", pedidoId)
                        .header("Authorization", bearer(tokenUsuario)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clienteId").value(clienteId))
                .andExpect(jsonPath("$.itens", hasSize(2)));
    }

    @Test
    @DisplayName("rejeita produto repetido no pedido")
    void deveRejeitarProdutoDuplicado() throws Exception {
        String tokenAdmin = login("admin@alfa.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();

        Long clienteId = criarCliente(tokenAdmin, "Cliente Duplicado " + sufixo);
        Long produtoId = criarProduto(tokenAdmin, "SKU-DUP-" + sufixo, new BigDecimal("10.00"), true);

        String corpo = objectMapper.writeValueAsString(Map.of(
                "clienteId", clienteId,
                "itens", List.of(
                        Map.of("produtoId", produtoId, "quantidade", 1),
                        Map.of("produtoId", produtoId, "quantidade", 2)
                )
        ));

        mockMvc.perform(post("/api/v1/pedidos")
                        .header("Authorization", bearer(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("mais de uma vez")));
    }

    @Test
    @DisplayName("rejeita produto inativo")
    void deveRejeitarProdutoInativo() throws Exception {
        String token = login("admin@alfa.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();

        Long clienteId = criarCliente(token, "Cliente Produto Inativo " + sufixo);
        Long produtoId = criarProduto(token, "SKU-INA-" + sufixo, new BigDecimal("10.00"), false);

        String corpo = objectMapper.writeValueAsString(Map.of(
                "clienteId", clienteId,
                "itens", List.of(Map.of("produtoId", produtoId, "quantidade", 1))
        ));

        mockMvc.perform(post("/api/v1/pedidos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("inativo")));
    }

    @Test
    @DisplayName("pedido não referencia cliente nem produto de outro tenant")
    void deveIsolarPedidoEntreTenants() throws Exception {
        String tokenAlfa = login("admin@alfa.exemplo.com", "Senha@123");
        String tokenBeta = login("admin@beta.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();

        Long clienteAlfa = criarCliente(tokenAlfa, "Cliente Alfa " + sufixo);
        Long produtoAlfa = criarProduto(tokenAlfa, "SKU-ALFA-" + sufixo, new BigDecimal("10.00"), true);

        // Cliente de outro tenant não pode ser usado.
        String pedidoComClienteAlfa = objectMapper.writeValueAsString(Map.of(
                "clienteId", clienteAlfa,
                "itens", List.of(Map.of("produtoId", produtoAlfa, "quantidade", 1))
        ));
        mockMvc.perform(post("/api/v1/pedidos")
                        .header("Authorization", bearer(tokenBeta))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoComClienteAlfa))
                .andExpect(status().isNotFound());

        // Produto de outro tenant não pode ser usado nem com cliente do próprio tenant.
        Long clienteBeta = criarCliente(tokenBeta, "Cliente Beta " + sufixo);
        String pedidoComProdutoAlfa = objectMapper.writeValueAsString(Map.of(
                "clienteId", clienteBeta,
                "itens", List.of(Map.of("produtoId", produtoAlfa, "quantidade", 1))
        ));
        mockMvc.perform(post("/api/v1/pedidos")
                        .header("Authorization", bearer(tokenBeta))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoComProdutoAlfa))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("apenas ADMIN confirma e cancela; pedido confirmado não pode ser cancelado")
    void deveControlarTransicoesDeStatusEPerfis() throws Exception {
        String tokenAdmin = login("admin@alfa.exemplo.com", "Senha@123");
        String tokenUsuario = login("usuario@alfa.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();

        Long clienteId = criarCliente(tokenAdmin, "Cliente Status " + sufixo);
        Long produtoId = criarProduto(tokenAdmin, "SKU-STA-" + sufixo, new BigDecimal("30.00"), true);
        JsonNode pedido = criarPedido(tokenUsuario, clienteId, List.of(Map.of("produtoId", produtoId, "quantidade", 1)));
        long pedidoId = pedido.get("id").asLong();

        // USUARIO não confirma.
        mockMvc.perform(post("/api/v1/pedidos/{id}/confirmar", pedidoId)
                        .header("Authorization", bearer(tokenUsuario)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));

        // ADMIN confirma.
        mockMvc.perform(post("/api/v1/pedidos/{id}/confirmar", pedidoId)
                        .header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMADO"));

        // Pedido confirmado não pode ser cancelado.
        mockMvc.perform(post("/api/v1/pedidos/{id}/cancelar", pedidoId)
                        .header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isUnprocessableEntity());

        // USUARIO também não cancela.
        mockMvc.perform(post("/api/v1/pedidos/{id}/cancelar", pedidoId)
                        .header("Authorization", bearer(tokenUsuario)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN cancela pedido aberto")
    void deveCancelarPedidoAberto() throws Exception {
        String tokenAdmin = login("admin@beta.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();

        Long clienteId = criarCliente(tokenAdmin, "Cliente Cancelar " + sufixo);
        Long produtoId = criarProduto(tokenAdmin, "SKU-CAN-" + sufixo, new BigDecimal("15.00"), true);
        JsonNode pedido = criarPedido(tokenAdmin, clienteId, List.of(Map.of("produtoId", produtoId, "quantidade", 2)));

        mockMvc.perform(post("/api/v1/pedidos/{id}/cancelar", pedido.get("id").asLong())
                        .header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.valorTotal").value(30.00));
    }

    @Test
    @DisplayName("status inválido no filtro devolve 400")
    void deveRejeitarStatusInvalido() throws Exception {
        String token = login("admin@alfa.exemplo.com", "Senha@123");

        mockMvc.perform(get("/api/v1/pedidos")
                        .param("status", "INEXISTENTE")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Parâmetro inválido"));
    }

    private Long criarCliente(String token, String nome) throws Exception {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", nome,
                "email", "cliente-" + sufixo + "@exemplo.com",
                "documento", "DOC" + sufixo,
                "ativo", true
        ));

        MvcResult resultado = mockMvc.perform(post("/api/v1/clientes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andReturn();

        return lerId(resultado);
    }

    private Long criarProduto(String token, String sku, BigDecimal preco, boolean ativo) throws Exception {
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", "Produto " + sku,
                "descricao", "Produto de teste",
                "preco", preco,
                "sku", sku,
                "ativo", ativo
        ));

        MvcResult resultado = mockMvc.perform(post("/api/v1/produtos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andReturn();

        return lerId(resultado);
    }

    private JsonNode criarPedido(String token, Long clienteId, List<Map<String, Object>> itens) throws Exception {
        String corpo = objectMapper.writeValueAsString(Map.of(
                "clienteId", clienteId,
                "observacao", "Pedido criado em teste",
                "itens", itens
        ));

        MvcResult resultado = mockMvc.perform(post("/api/v1/pedidos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private Long lerId(MvcResult resultado) throws Exception {
        JsonNode json = objectMapper.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return json.get("id").asLong();
    }

    private String sufixoUnico() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
