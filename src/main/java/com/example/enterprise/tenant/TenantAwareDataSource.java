package com.example.enterprise.tenant;

import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.concurrent.Executor;

/**
 * DataSource que publica o tenant da requisição como configuração de sessão do PostgreSQL.
 *
 * <p>Toda conexão emprestada recebe {@code set_config('app.tenant_id', ?, false)} antes de
 * ser devolvida ao chamador, e tem a configuração limpa no {@code close()}. Assim as policies
 * de RLS enxergam o mesmo tenant que o Hibernate usa via {@code @TenantId}.</p>
 *
 * <p>O uso de proxy de {@link Connection} é necessário porque o pool Hikari devolve um proxy
 * próprio: interceptamos apenas o fechamento e delegamos todos os outros métodos.</p>
 */
public class TenantAwareDataSource extends DelegatingDataSource {

    private static final String SQL_DEFINIR_TENANT = "select set_config('app.tenant_id', ?, false)";

    /** Executor síncrono usado por {@link Connection#abort(Executor)}. */
    private static final Executor EXECUTOR_DIRETO = command -> command.run();

    public TenantAwareDataSource(DataSource delegate) {
        super(delegate);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return preparar(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        // Mantém o mesmo contrato quando um chamador pede credenciais explícitas.
        return preparar(super.getConnection(username, password));
    }

    private Connection preparar(Connection conexao) throws SQLException {
        try {
            // Aplica o tenant corrente (vazio fora de requisição autenticada) antes de entregar.
            definirTenant(conexao, TenantContext.obterOuVazio());
            return criarProxy(conexao);
        } catch (SQLException ex) {
            // Nunca devolve ao pool uma conexão cujo tenant não foi aplicado com sucesso.
            try {
                conexao.close();
            } catch (SQLException aoFechar) {
                ex.addSuppressed(aoFechar);
            }
            throw ex;
        }
    }

    private static Connection criarProxy(Connection conexao) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                new HandlerConexao(conexao)
        );
    }

    private static void definirTenant(Connection conexao, String tenantId) throws SQLException {
        try (PreparedStatement stmt = conexao.prepareStatement(SQL_DEFINIR_TENANT)) {
            // false = valor da sessão; permanece até o reset no close (ou até o próximo empréstimo).
            stmt.setString(1, tenantId);
            // set_config retorna uma linha; execute() funciona tanto para SELECT quanto para DML.
            stmt.execute();
        }
    }

    /**
     * Intercepta o close para limpar o tenant. Demais chamadas seguem para a conexão real.
     */
    private static final class HandlerConexao implements InvocationHandler {

        private final Connection conexao;
        private boolean fechada;

        private HandlerConexao(Connection conexao) {
            this.conexao = conexao;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if ("close".equals(method.getName()) && method.getParameterCount() == 0) {
                fechar();
                return null;
            }
            // Identidade do proxy: evita que frameworks confundam duas conexões embrulhadas.
            if ("equals".equals(method.getName()) && method.getParameterCount() == 1) {
                return proxy == args[0];
            }
            if ("hashCode".equals(method.getName()) && method.getParameterCount() == 0) {
                return System.identityHashCode(proxy);
            }
            if ("toString".equals(method.getName()) && method.getParameterCount() == 0) {
                return "ConexaoTenantAware[" + conexao + "]";
            }
            try {
                // Inclui unwrap/isWrapperFor: o Hikari e o Hibernate precisam da conexão real.
                return method.invoke(conexao, args);
            } catch (InvocationTargetException ex) {
                throw ex.getCause();
            }
        }

        private synchronized void fechar() throws SQLException {
            // Marca antes de qualquer operação: close repetido não executa nada, mesmo em erro.
            if (fechada) {
                return;
            }
            fechada = true;

            try {
                definirTenant(conexao, "");
            } catch (SQLException ex) {
                // Se não foi possível limpar, aborta a conexão física para não contaminar o pool.
                try {
                    conexao.abort(EXECUTOR_DIRETO);
                } catch (SQLException aoAbortar) {
                    ex.addSuppressed(aoAbortar);
                }
                try {
                    conexao.close();
                } catch (SQLException aoFechar) {
                    ex.addSuppressed(aoFechar);
                }
                throw ex;
            }
            conexao.close();
        }
    }
}
