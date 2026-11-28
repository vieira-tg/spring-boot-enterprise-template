# Row Level Security (RLS) no PostgreSQL

Este documento explica a segunda camada de isolamento multi-tenant do template: o **Row Level
Security (RLS) do PostgreSQL**, aplicado pela migration `V6__habilita_rls.sql`.

> RLS é **defesa em profundidade**. Ele não substitui o JWT, o `@TenantId` do Hibernate nem as
> regras de serviço. Ele existe para o caso de uma consulta escapar da camada de aplicação.

---

## 1. O problema

O isolamento principal já acontece na aplicação:

- o filtro JWT lê o claim `tenant` e grava no `TenantContext`;
- o `CurrentTenantIdentifierResolver` informa esse valor ao Hibernate;
- o `@TenantId` adiciona o tenant automaticamente em `SELECT`, `INSERT`, `UPDATE` e `DELETE`.

Isso funciona, mas é uma barreira **dentro do processo Java**. Se surgir:

- uma consulta nativa (`JdbcTemplate`, `@Query(nativeQuery = true)`) sem filtro;
- uma rotina administrativa ou job esquecido de definir o `TenantContext`;
- um bug de mapeamento que deixe de anotar uma entidade nova;

...o banco devolveria linhas de outros tenants. O RLS resolve isso **no banco**: o PostgreSQL
filtra as linhas antes de devolvê-las, independentemente de quem escreveu a consulta.

### Camadas diferentes, complementares

| Camada | Onde atua | O que garante | O que não garante |
|---|---|---|---|
| JWT + `SecurityConfig` | HTTP | autenticação, perfis, claim `tenant` confiável | não filtra SQL por si só |
| `@TenantId` + resolver | Hibernate/JPA | filtro transparente nas entidades de negócio | consultas nativas e JDBC direto |
| **RLS** | PostgreSQL | nenhuma linha de outro tenant sai do banco | não autentica usuário, não valida JWT |

As três usam a **mesma origem**: o claim `tenant` do access token. Nunca aceitamos `tenantId`
de parâmetro, header ou body (regra `AI_RULES.md`).

---

## 2. Como o `app.tenant_id` chega ao banco

O PostgreSQL expõe configurações de sessão arbitrárias via `current_setting('chave', true)`.
A V6 cria policies que comparam a coluna de tenant com essa configuração:

```sql
tenant_id = nullif(current_setting('app.tenant_id', true), '')
```

- o segundo argumento `true` evita erro se a chave nunca foi definida;
- `nullif(..., '')` transforma string vazia em `NULL`;
- comparação com `NULL` resulta em "desconhecido" → **nenhuma linha passa** (falha fechada).

### O wrapper `TenantAwareDataSource`

`TenantAwareDataSource` estende `DelegatingDataSource` e envolve o Hikari. Em cada
`getConnection()`:

1. obtém a conexão do pool;
2. executa `select set_config('app.tenant_id', ?, false)` com `TenantContext.obterOuVazio()`;
3. devolve um proxy de `Connection`.

`obterOuVazio()` **não** usa o tenant técnico `public` (que o Hibernate usa no startup e no
login). Sem tenant autenticado, a configuração fica vazia e o RLS nega o acesso às tabelas de
negócio.

O proxy intercepta apenas `close()`:

- reseta `app.tenant_id` para `''` **antes** de devolver a conexão ao pool;
- marca a conexão como fechada antes do reset, tornando `close()` idempotente;
- se o reset falhar, chama `abort()` e `close()` na conexão física para não devolver ao pool
  uma conexão contaminada;
- todos os outros métodos (inclusive `unwrap`/`isWrapperFor`) são delegados à conexão real.

Além disso, como **toda** aquisição reaplica a configuração, uma conexão eventualmente
contaminada é corrigida no próximo empréstimo — segunda rede de segurança.

> `set_config(..., false)` é escopo de **sessão** (não de transação), por isso sobrevive a
> commits e rollback dentro da mesma conexão. A limpeza no `close()` é obrigatória.

---

## 3. Papéis: aplicação × migração

| Conta | Características | Uso |
|---|---|---|
| `enterprise_app` | `LOGIN NOSUPERUSER NOBYPASSRLS`, não é dona das tabelas | pool Hikari da aplicação |
| `enterprise` (admin do container) | superuser | Flyway, seeds e administração |

A aplicação **não é dona das tabelas** nem superuser: se fosse, o RLS não a conteria. A
migration usa `ALTER TABLE ... ENABLE ROW LEVEL SECURITY` **e** `FORCE ROW LEVEL SECURITY`,
de modo que até o dono fica sujeito às policies. O administrador continua ignorando o RLS
porque superuser sempre bypassa (mesmo com `FORCE`).

A role da aplicação recebe apenas:

- `CONNECT` no banco atual e `USAGE` em `public`;
- `SELECT` em `tenants`, `usuarios`, `usuario_perfis`;
- `SELECT/INSERT/UPDATE/DELETE` nas tabelas de negócio, `_aud`, `revisoes` e `refresh_tokens`;
- `USAGE, SELECT` nas sequences (identity e `revisoes_seq`, usada pelo Envers).

**Sem acesso a `flyway_schema_history`.** A aplicação nunca lê nem escreve o histórico de
migrações.

A senha vem de `spring.flyway.placeholders.appPassword`, que por sua vez lê
`DB_APP_PASSWORD`. A V6 usa `execute format(... %L ...)`: a senha é um valor literal seguro,
mesmo contendo aspas, e o bloco é idempotente (`CREATE ROLE` se não existe, `ALTER ROLE` se
já existe). Detalhe importante: o substituidor de placeholders do Flyway não reconhece o
marcador quando ele vem colado no delimitador de dollar-quote (`$pwd$${appPassword}$pwd$`).
Por isso a V6 coloca o marcador entre quebras de linha e usa `btrim(..., E'\n\r')` para
remover apenas essas quebras antes de passar a senha ao `%L`.

### Boot 4: dois DataSources

A aplicação define explicitamente (em `DataSourceConfig`):

- um `HikariDataSource` com `@ConfigurationProperties("spring.datasource.hikari")`, construído
  por `DataSourceProperties#initializeDataSourceBuilder()` com as credenciais de
  `enterprise_app`;
- um bean `@Primary DataSource` que embrulha esse Hikari no `TenantAwareDataSource`.

O Flyway usa outro DataSource. Em Spring Boot 4,
`FlywayAutoConfiguration#getMigrationDataSource` escolhe nesta ordem:

1. um bean `flywayDataSource`, se existir;
2. um `SimpleDriverDataSource` novo quando `spring.flyway.url` está definido;
3. um datasource derivado do da aplicação quando só `spring.flyway.user` está definido;
4. o datasource da aplicação como último recurso.

Por isso configuramos **`spring.flyway.url` explícito**, além de `user`/`password`. Com URL
própria, o Boot entra no caso 2 e cria um `SimpleDriverDataSource` administrativo. Isso evita
que o Hikari da aplicação tente abrir conexão como `enterprise_app` antes de a V6 criar a
role — um risco clássico de "dependência circular" no startup. O mesmo é feito nos testes via
`registry.add("spring.flyway.url", POSTGRES::getJdbcUrl)`.

```mermaid
flowchart LR
    A[Cliente envia JWT] --> B[SecurityConfig valida token]
    B --> C[TenantFilter lê claim tenant]
    C --> D[TenantContext da thread]
    D --> E[TenantAwareDataSource.getConnection]
    E --> F[set_config app.tenant_id falso]
    F --> G[Hikari -> PostgreSQL]
    G --> H{policy RLS}
    H -->|tenant igual| I[ linhas liberadas ]
    H -->|tenant diferente/vazio| J[ zero linhas ]
    E --> K[close: set_config vazio]
    K --> L[conexão volta ao pool]
    D -. Hibernate .-> M[@TenantId na entidade]
    M --> G
    N[Flyway: URL + user admin] --> O[SimpleDriverDataSource]
    O --> P[migrations ignoram RLS]
```

---

## 4. Quais tabelas são protegidas

### Com RLS (`ENABLE` + `FORCE`) e coluna `tenant_id`

| Tabela | Por quê |
|---|---|
| `clientes` | dados de negócio do tenant |
| `produtos` | dados de negócio do tenant |
| `pedidos` | cabeçalho de venda |
| `pedido_itens` | itens de venda (FK composta por tenant) |
| `clientes_aud` | histórico Envers; não pode vazar snapshot de outro tenant |
| `produtos_aud` | idem |
| `pedidos_aud` | idem |
| `pedido_itens_aud` | idem |

### Com RLS e coluna `tenant` (sem `_id`)

| Tabela | Por quê |
|---|---|
| `revisoes` | entidade de revisão do Envers; `RevisaoListener` grava o tenant do `TenantContext` |

### Sem RLS (de propósito)

| Tabela | Por quê |
|---|---|
| `tenants` | catálogo global; o login precisa procurar o tenant pelo `codigo` antes de autenticar |
| `usuarios` | login acontece **antes** de existir tenant autenticado; a busca é por e-mail global |
| `usuario_perfis` | carregado junto com o usuário no mesmo instante do login |
| `refresh_tokens` | o refresh vem de um token sem claim de tenant válido para negócio; a validação compara `tenant` do claim com `registro.getTenantId()` no `AuthService` |
| `flyway_schema_history` | nunca é acessada pela aplicação (e não recebe grants) |

Se RLS fosse aplicado a `usuarios` ou `refresh_tokens`, o login e o refresh quebrariam: não
há `app.tenant_id` confiável naquele momento.

---

## 5. Exemplo de policy (V6)

```sql
alter table clientes enable row level security;
alter table clientes force row level security;

create policy rls_isolamento_tenant on clientes
    using (tenant_id = nullif(current_setting('app.tenant_id', true), ''))
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), ''));
```

- `USING` filtra linhas de `SELECT`, `UPDATE` e `DELETE`;
- `WITH CHECK` impede `INSERT`/`UPDATE` que tentem gravar tenant diferente do contexto;
- em `revisoes`, troque `tenant_id` por `tenant`.

---

## 6. Teste manual cross-tenant

Execute psql **como `enterprise_app`** (não como admin, que bypassa RLS):

```bash
PGPASSWORD=enterprise_app psql -h localhost -U enterprise_app -d enterprise
```

```sql
-- 1) Dentro do tenant A: vê apenas linhas do A.
select set_config('app.tenant_id', 'tenant-alfa', false);
select id, tenant_id from clientes;

-- 2) Troca o contexto: as linhas do A desaparecem.
select set_config('app.tenant_id', 'tenant-beta', false);
select id, tenant_id from clientes;          -- zero linhas do tenant-alfa

-- 3) Tentativa de gravar no A estando no contexto B: deve falhar.
insert into clientes (tenant_id, nome, email, documento)
values ('tenant-alfa', 'Invasor', 'invasor@exemplo.com', 'INV-1');
-- ERRO: new row violates row-level security policy for table "clientes"

-- 4) Sem tenant: falha fechada.
select set_config('app.tenant_id', '', false);
select count(*) from clientes;               -- 0

-- 5) Admin (psql -U enterprise) vê tudo, mesmo com FORCE RLS: superuser bypassa.
```

Passo a passo completo:

1. `cp .env.example .env` (valores dev já funcionam) e `docker compose up -d` — **não** é
   necessário fazer nada manualmente: a V6 cria a role e aplica as policies.
2. Aguarde o healthcheck e `docker compose logs app` até o Flyway aplicar `V6`.
3. Abra duas abas: uma com o admin (`-U enterprise`) e outra com `-U enterprise_app`.
4. Na aba da aplicação, rode os passos 1–4 do SQL acima.
5. Faça login na API (`admin@alfa.exemplo.com` / `Senha@123`) e repita uma consulta com o
   token: o wrapper deve definir `app.tenant_id = tenant-alfa` automaticamente.
6. Repita com o token de `admin@beta.exemplo.com`: o histórico/auditoria do alfa some.
7. Confirme na aba admin que `flyway_schema_history` **não** é legível por `enterprise_app`.

Os testes de integração `RlsIT` automatizam os itens 2–4 com Testcontainers.

---

## 7. Limitações e cuidados

- **RLS não autentica ninguém.** Se um jwt inválido virar `TenantContext`, o RLS vai aplicar
  esse tenant. A validação do token continua responsabilidade do Spring Security.
- **Admin bypassa.** Quem conecta com `enterprise`/superuser (ou qualquer role com
  `BYPASSRLS`) vê todas as linhas, mesmo com `FORCE`. Nunca use essa conta na aplicação.
- **Senha após V6.** A V6 é executada uma única vez. Trocar `DB_APP_PASSWORD` depois exige
  `alter role enterprise_app password '...'` (ou uma nova migration). O placeholder não é
  reavaliado em bancos já migrados.
- **`refresh_tokens`, `usuarios` e `tenants` ficam fora do RLS** para não quebrar login e
  refresh. O isolamento dessas operações é feito no `AuthService`.
- **`ALTER DEFAULT PRIVILEGES`** concede DML em tabelas futuras criadas pelo usuário de
  migração. Toda migration nova que crie tabela sensível deve revisar seus grants e decidir
  se entra ou não na lista de tabelas protegidas.
- **Consultas diretas fora da requisição HTTP** (JdbcTemplate em teste, job, script) não
  herdam o tenant do JWT. Chame `TenantContext.definir(...)` e limpe no `finally`, como faz
  `AuditoriaControllerIT`.
- **Envers**: `revisoes` e as `_aud` precisam dos grants e das policies. O `RevisaoListener`
  grava o tenant do `TenantContext`; se uma auditoria ocorrer sem tenant autenticado, o
  `WITH CHECK` da `revisoes` vai rejeitar a inserção — intencionalmente.
