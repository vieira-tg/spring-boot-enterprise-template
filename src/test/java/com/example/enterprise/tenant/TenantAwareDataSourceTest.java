package com.example.enterprise.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Teste unitário do wrapper de conexão: não depende de banco, apenas das chamadas JDBC.
 */
class TenantAwareDataSourceTest {

    private final DataSource delegate = mock(DataSource.class);
    private final Connection conexao = mock(Connection.class);
    private final PreparedStatement stmt = mock(PreparedStatement.class);

    @AfterEach
    void limparContexto() {
        TenantContext.limpar();
    }

    @Test
    @DisplayName("aplica o tenant ao emprestar e limpa ao fechar, uma única vez")
    void deveAplicarELimparTenant() throws Exception {
        prepararMocks();
        when(stmt.execute()).thenReturn(true);

        TenantContext.definir("tenant-alfa");
        Connection proxy = criarWrapper().getConnection();

        InOrder ordem = inOrder(stmt);
        ordem.verify(stmt).setString(1, "tenant-alfa");
        ordem.verify(stmt).execute();

        proxy.close();
        ordem.verify(stmt).setString(1, "");
        ordem.verify(stmt).execute();
        verify(conexao).close();

        // Segundo close não pode repetir nem o reset nem o fechamento da conexão real.
        proxy.close();
        verify(conexao, times(1)).close();
    }

    @Test
    @DisplayName("sem tenant autenticado aplica string vazia, não o tenant técnico")
    void deveUsarStringVaziaSemTenant() throws Exception {
        prepararMocks();
        when(stmt.execute()).thenReturn(true);

        criarWrapper().getConnection();
        verify(stmt).setString(1, "");
    }

    @Test
    @DisplayName("falha no reset aborta a conexão física para não contaminar o pool")
    void deveAbortarConexaoQuandoResetFalha() throws Exception {
        prepararMocks();
        when(stmt.execute()).thenReturn(true).thenThrow(new SQLException("reset falhou"));

        Connection proxy = criarWrapper().getConnection();
        assertThatThrownBy(proxy::close)
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("reset falhou");

        verify(conexao).abort(any(Executor.class));
        verify(conexao).close();

        // close repetido após a falha permanece idempotente.
        proxy.close();
        verify(conexao, times(1)).close();
    }

    private void prepararMocks() throws SQLException {
        when(delegate.getConnection()).thenReturn(conexao);
        when(conexao.prepareStatement(anyString())).thenReturn(stmt);
    }

    private TenantAwareDataSource criarWrapper() {
        return new TenantAwareDataSource(delegate);
    }
}
