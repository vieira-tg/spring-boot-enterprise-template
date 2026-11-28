package com.example.enterprise.auditoria;

import com.example.enterprise.suporte.TesteIntegracaoBase;
import com.example.enterprise.tenant.TenantContext;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes do histórico de auditoria: usuário, tenant, tipos de revisão e isolamento.
 */
class AuditoriaControllerIT extends TesteIntegracaoBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("histórico registra criação, alteração e exclusão com usuário e tenant corretos")
    void deveRegistrarHistoricoCompleto() throws Exception {
        String token = login("admin@alfa.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();
        Long clienteId = criarCliente(token, "Cliente Auditoria " + sufixo);

        // Alteração gera revisão MOD.
        String atualizado = objectMapper.writeValueAsString(Map.of(
                "nome", "Cliente Auditoria Alterado " + sufixo,
                "email", "auditoria-" + sufixo + "@exemplo.com",
                "documento", "AUD" + sufixo,
                "ativo", true
        ));
        mockMvc.perform(put("/api/v1/clientes/{id}", clienteId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(atualizado))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auditoria/clientes/{id}", clienteId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].tipoAlteracao").value("MOD"))
                .andExpect(jsonPath("$[0].usuario").value("admin@alfa.exemplo.com"))
                .andExpect(jsonPath("$[0].tenant").value("tenant-alfa"))
                .andExpect(jsonPath("$[0].entidade").value("Cliente"))
                .andExpect(jsonPath("$[1].tipoAlteracao").value("ADD"));

        // Exclusão gera revisão DEL com snapshot preservado.
        mockMvc.perform(delete("/api/v1/clientes/{id}", clienteId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/auditoria/clientes/{id}", clienteId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].tipoAlteracao").value("DEL"))
                .andExpect(jsonPath("$[0].usuario").value("admin@alfa.exemplo.com"))
                .andExpect(jsonPath("$[0].tenant").value("tenant-alfa"));
    }

    @Test
    @DisplayName("histórico de pedido audita cabeçalho e itens")
    void deveAuditarPedidoEItens() throws Exception {
        String token = login("admin@alfa.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();

        Long clienteId = criarCliente(token, "Cliente Pedido Auditoria " + sufixo);
        Long produtoId = criarProduto(token, "SKU-AUD-" + sufixo, new BigDecimal("12.50"));
        Long pedidoId = criarPedido(token, clienteId, produtoId);

        mockMvc.perform(get("/api/v1/auditoria/pedidos/{id}", pedidoId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].tipoAlteracao").value("ADD"))
                .andExpect(jsonPath("$[0].usuario").value("admin@alfa.exemplo.com"))
                .andExpect(jsonPath("$[0].tenant").value("tenant-alfa"));

        mockMvc.perform(post("/api/v1/pedidos/{id}/confirmar", pedidoId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auditoria/pedidos/{id}", pedidoId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].tipoAlteracao").value("MOD"));

        // Confirma que o item também foi persistido na tabela de auditoria.
        // Esta consulta é direta (fora da requisição HTTP), então o wrapper de conexão
        // não recebe o tenant do JWT: ele precisa ser definido explicitamente por causa do RLS.
        TenantContext.definir("tenant-alfa");
        Integer itensAuditados;
        try {
            itensAuditados = jdbcTemplate.queryForObject(
                    "select count(*) from pedido_itens_aud where pedido_id = ? and tenant_id = ?",
                    Integer.class,
                    pedidoId,
                    "tenant-alfa"
            );
        } finally {
            TenantContext.limpar();
        }
        assertThat(itensAuditados).isEqualTo(1);
    }

    @Test
    @DisplayName("tenant B não vê histórico de entidade do tenant A")
    void deveIsolarHistoricoEntreTenants() throws Exception {
        String tokenAlfa = login("admin@alfa.exemplo.com", "Senha@123");
        String tokenBeta = login("admin@beta.exemplo.com", "Senha@123");
        String sufixo = sufixoUnico();

        Long clienteId = criarCliente(tokenAlfa, "Cliente Histórico " + sufixo);

        mockMvc.perform(get("/api/v1/auditoria/clientes/{id}", clienteId)
                        .header("Authorization", bearer(tokenBeta)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("USUARIO não acessa auditoria e entidade inválida devolve 400")
    void deveProtegerEndpointDeAuditoria() throws Exception {
        String tokenUsuario = login("usuario@alfa.exemplo.com", "Senha@123");
        String tokenAdmin = login("admin@alfa.exemplo.com", "Senha@123");

        mockMvc.perform(get("/api/v1/auditoria/clientes/1")
                        .header("Authorization", bearer(tokenUsuario)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));

        mockMvc.perform(get("/api/v1/auditoria/desconhecida/1")
                        .header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("Entidade inválida")));
    }

    private Long criarCliente(String token, String nome) throws Exception {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", nome,
                "email", "hist-" + sufixo + "@exemplo.com",
                "documento", "HIS" + sufixo,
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

    private Long criarProduto(String token, String sku, BigDecimal preco) throws Exception {
        String corpo = objectMapper.writeValueAsString(Map.of(
                "nome", "Produto " + sku,
                "descricao", "Produto de teste de auditoria",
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
        return lerId(resultado);
    }

    private Long criarPedido(String token, Long clienteId, Long produtoId) throws Exception {
        String corpo = objectMapper.writeValueAsString(Map.of(
                "clienteId", clienteId,
                "itens", List.of(Map.of("produtoId", produtoId, "quantidade", 2))
        ));
        MvcResult resultado = mockMvc.perform(post("/api/v1/pedidos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andReturn();
        return lerId(resultado);
    }

    private Long lerId(MvcResult resultado) throws Exception {
        JsonNode json = objectMapper.readTree(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return json.get("id").asLong();
    }

    private String sufixoUnico() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
