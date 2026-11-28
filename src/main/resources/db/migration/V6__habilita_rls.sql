-- Row Level Security (RLS) como defesa em profundidade do multi-tenancy.
--
-- Duas contas com papéis distintos:
--   * enterprise_app  -> usada pela aplicação, sem BYPASSRLS, sujeita às policies;
--   * usuário de migração (admin, superuser no container) -> cria objetos e ignora RLS.
--
-- A senha do usuário da aplicação vem do placeholder Flyway "appPassword", alimentado por
-- DB_APP_PASSWORD. O valor é passado como %L dentro de execute format, então aspas na senha
-- não quebram o SQL. O bloco é idempotente: se a role já existir, apenas a ajusta.

do $rls$
declare
    -- As quebras de linha separam o placeholder do delimitador $pwd$: o substituidor de
    -- placeholders do Flyway não reconhece o marcador colado em '$'. btrim remove só essas
    -- quebras, preservando o valor exato da senha (inclusive aspas, via %L mais abaixo).
    v_senha text := btrim($pwd$
${appPassword}
$pwd$, E'\n\r');
begin
    if not exists (select 1 from pg_roles where rolname = 'enterprise_app') then
        execute format(
            'create role enterprise_app login nosuperuser nobypassrls password %L',
            v_senha
        );
    else
        execute format(
            'alter role enterprise_app login nosuperuser nobypassrls password %L',
            v_senha
        );
    end if;
end
$rls$;

-- CONNECT no banco corrente (o nome não pode ser literaliado em GRANT, por isso execute format).
do $rls$
begin
    execute format('grant connect on database %I to enterprise_app', current_database());
end
$rls$;

grant usage on schema public to enterprise_app;

-- Catálogo de autenticação: somente leitura. Essas tabelas NÃO têm RLS porque o login e o
-- refresh acontecem antes de existir um tenant autenticado.
grant select on tenants, usuarios, usuario_perfis to enterprise_app;

-- Tabelas de negócio, tabelas de auditoria do Envers e infraestrutura de refresh.
-- refresh_tokens recebe DML mas não recebe RLS: o refresh é validado claim a claim no serviço.
grant select, insert, update, delete on
    clientes,
    produtos,
    pedidos,
    pedido_itens,
    clientes_aud,
    produtos_aud,
    pedidos_aud,
    pedido_itens_aud,
    revisoes,
    refresh_tokens
to enterprise_app;

-- Sequences de identity e a sequence de revisão do Envers.
grant usage, select on all sequences in schema public to enterprise_app;

-- Objetos criados no futuro pelo usuário de migração seguem o mesmo modelo de grants.
-- Atenção: toda migration nova que crie tabela sensível deve revisar explicitamente os grants.
alter default privileges in schema public
    grant select, insert, update, delete on tables to enterprise_app;
alter default privileges in schema public
    grant usage, select on sequences to enterprise_app;

-- flyway_schema_history fica de fora de propósito: a aplicação nunca lê nem escreve nela.
-- =====================================================================================
-- Policies de isolamento.
--
-- current_setting(..., true) devolve NULL quando a chave não existe (segundo argumento =
-- "sem erro"). nullif(..., '') transforma a string vazia em NULL. Como toda comparação com
-- NULL é desconhecida, nenhuma linha passa quando não há tenant autenticado: falha fechada.
-- FORCE submete até o dono da tabela à policy; o admin é superuser e continua bypassando.
-- =====================================================================================

-- Negócio: coluna tenant_id.
alter table clientes enable row level security;
alter table clientes force row level security;
drop policy if exists rls_isolamento_tenant on clientes;
create policy rls_isolamento_tenant on clientes
    using (tenant_id = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), ''));

alter table produtos enable row level security;
alter table produtos force row level security;
drop policy if exists rls_isolamento_tenant on produtos;
create policy rls_isolamento_tenant on produtos
    using (tenant_id = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), ''));

alter table pedidos enable row level security;
alter table pedidos force row level security;
drop policy if exists rls_isolamento_tenant on pedidos;
create policy rls_isolamento_tenant on pedidos
    using (tenant_id = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), ''));

alter table pedido_itens enable row level security;
alter table pedido_itens force row level security;
drop policy if exists rls_isolamento_tenant on pedido_itens;
create policy rls_isolamento_tenant on pedido_itens
    using (tenant_id = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), ''));

-- Auditoria: tabelas _aud também usam tenant_id.
alter table clientes_aud enable row level security;
alter table clientes_aud force row level security;
drop policy if exists rls_isolamento_tenant on clientes_aud;
create policy rls_isolamento_tenant on clientes_aud
    using (tenant_id = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), ''));

alter table produtos_aud enable row level security;
alter table produtos_aud force row level security;
drop policy if exists rls_isolamento_tenant on produtos_aud;
create policy rls_isolamento_tenant on produtos_aud
    using (tenant_id = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), ''));

alter table pedidos_aud enable row level security;
alter table pedidos_aud force row level security;
drop policy if exists rls_isolamento_tenant on pedidos_aud;
create policy rls_isolamento_tenant on pedidos_aud
    using (tenant_id = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), ''));

alter table pedido_itens_aud enable row level security;
alter table pedido_itens_aud force row level security;
drop policy if exists rls_isolamento_tenant on pedido_itens_aud;
create policy rls_isolamento_tenant on pedido_itens_aud
    using (tenant_id = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), ''));

-- Revisões do Envers: a coluna se chama apenas "tenant" (sem sufixo _id).
alter table revisoes enable row level security;
alter table revisoes force row level security;
drop policy if exists rls_isolamento_tenant on revisoes;
create policy rls_isolamento_tenant on revisoes
    using (tenant = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant = nullif(current_setting('app.tenant_id', true), ''));

-- Sem RLS em tenants, usuarios, usuario_perfis nem refresh_tokens:
-- login, consulta de perfil e refresh ocorrem antes de existir tenant autenticado.
