package com.example.enterprise.tenant;

import com.example.enterprise.suporte.TesteIntegracaoBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Prova, contra um PostgreSQL real, que o RLS aplica o isolamento mesmo quando a consulta
 * não contém filtro de tenant. Todas as consultas usam o DataSource da aplicação, que
 * conecta como enterprise_app (sem BYPASSRLS).
 */
class RlsIT extends TesteIntegracaoBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("a aplicação conecta como enterprise_app e publica o tenant na conexão")
    void deveConectarComoUsuarioDaAplicacao() {
        String usuario = jdbcTemplate.queryForObject("select current_user", String.class);
        assertThat(usuario).isEqualTo("enterprise_app");

        // O wrapper escreve app.tenant_id na conexão antes de entregá-la ao JdbcTemplate.
        TenantContext.definir("tenant-alfa");
        try {
            String tenantNaConexao = jdbcTemplate.queryForObject(
                    "select current_setting('app.tenant_id', true)", String.class);
            assertThat(tenantNaConexao).isEqualTo("tenant-alfa");
        } finally {
            TenantContext.limpar();
        }
    }

    @Test
    @DisplayName("tenant B não lê registros do tenant A, mas o tenant A lê os seus")
    void deveIsolarLeituraEntreTenants() {
        Long id = inserirCliente("tenant-alfa");
        try {
            TenantContext.definir("tenant-beta");
            Integer vistosPorBeta;
            try {
                // Sem filtro explícito: quem impede o vazamento é a policy de RLS.
                vistosPorBeta = jdbcTemplate.queryForObject(
                        "select count(*) from clientes where id = ?", Integer.class, id);
            } finally {
                TenantContext.limpar();
            }
            assertThat(vistosPorBeta).isZero();

            TenantContext.definir("tenant-alfa");
            Integer vistosPorAlfa;
            try {
                vistosPorAlfa = jdbcTemplate.queryForObject(
                        "select count(*) from clientes where id = ?", Integer.class, id);
            } finally {
                TenantContext.limpar();
            }
            assertThat(vistosPorAlfa).isEqualTo(1);
        } finally {
            // Remove a fixture com o tenant correto; fora disso o RLS impediria a exclusão.
            TenantContext.definir("tenant-alfa");
            try {
                jdbcTemplate.update("delete from clientes where id = ?", id);
            } finally {
                TenantContext.limpar();
            }
        }
    }

    @Test
    @DisplayName("escrita com tenant divergente do contexto falha por row-level security")
    void deveNegarEscritaComTenantDivergente() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        TenantContext.definir("tenant-beta");
        try {
            assertThatThrownBy(() -> jdbcTemplate.update(
                    "insert into clientes (tenant_id, nome, email, documento) values (?, ?, ?, ?)",
                    "tenant-alfa",
                    "Cliente Invasor " + sufixo,
                    "invasor-" + sufixo + "@exemplo.com",
                    "INV" + sufixo
            ))
                    .isInstanceOf(DataAccessException.class)
                    // A mensagem de topo é "bad SQL grammar"; a causa raiz traz a policy.
                    .hasStackTraceContaining("row-level security");
        } finally {
            TenantContext.limpar();
        }
    }

    private Long inserirCliente(String tenantId) {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        TenantContext.definir(tenantId);
        try {
            return jdbcTemplate.queryForObject(
                    "insert into clientes (tenant_id, nome, email, documento) values (?, ?, ?, ?) returning id",
                    Long.class,
                    tenantId,
                    "Cliente RLS " + sufixo,
                    "rls-" + sufixo + "@exemplo.com",
                    "RLS" + sufixo
            );
        } finally {
            TenantContext.limpar();
        }
    }
}
