package com.example.enterprise.tenant;

/**
 * Guarda o tenant da requisição atual na thread de execução.
 *
 * <p>O preenchimento acontece exclusivamente a partir do claim {@code tenant} do JWT de acesso.
 * O valor nunca é lido de parâmetros, headers ou bodies enviados pelo cliente.</p>
 */
public final class TenantContext {

    /**
     * Tenant técnico usado apenas durante o startup e operações sem autenticação (login).
     * Nenhuma entidade de negócio é consultada nesse contexto.
     */
    public static final String TENANT_PADRAO = "public";

    private static final ThreadLocal<String> TENANT_ATUAL = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void definir(String tenantId) {
        TENANT_ATUAL.set(tenantId);
    }

    public static String obter() {
        return TENANT_ATUAL.get();
    }

    public static String obterOuPadrao() {
        String tenant = TENANT_ATUAL.get();
        return (tenant == null || tenant.isBlank()) ? TENANT_PADRAO : tenant;
    }

    /**
     * Tenant a ser aplicado na conexão JDBC.
     *
     * <p>Diferentemente de {@link #obterOuPadrao()}, NÃO usa o tenant técnico {@code public}.
     * Sem tenant autenticado a configuração {@code app.tenant_id} fica vazia, o que faz as
     * policies do PostgreSQL negarem o acesso às tabelas de negócio (falha fechada).</p>
     */
    public static String obterOuVazio() {
        String tenant = TENANT_ATUAL.get();
        return (tenant == null || tenant.isBlank()) ? "" : tenant;
    }

    public static void limpar() {
        TENANT_ATUAL.remove();
    }
}
