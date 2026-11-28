# Arquitetura

## Visão geral

API REST corporativa de referência, multi-tenant, construída com Java 21 e Spring Boot 4.2.x. O domínio é genérico: **Cliente**, **Produto** e **Pedido**. O objetivo é demonstrar, em um único repositório, decisões comuns de sistemas corporativos: isolamento de dados por tenant em duas camadas (Hibernate + RLS), autenticação JWT com rotação de refresh, autorização por perfil, auditoria de alterações, erros padronizados, paginação e operação via containers.

```mermaid
flowchart LR
    U[Cliente HTTP] -->|Bearer JWT| F[Filtros Spring Security]
    F --> T[TenantFilter]
    T --> C[Controllers REST]
    C --> S[Services]
    S --> R[Repositories Spring Data]
    R --> H[Hibernate 7 + @TenantId]
    H --> DS[TenantAwareDataSource]
    DS --> P[(PostgreSQL + RLS)]
    S --> E[Hibernate Envers]
    E --> P
    S --> D[DTO records]
    C --> D
    F --> J[Nimbus JWT Decoder]
    A[AuthController] --> N[Nimbus JWT Encoder]
    N --> U
```

## Decisões arquiteturais

### Multi-tenancy por coluna discriminadora

- Banco único, schema único.
- Todas as tabelas de negócio (`clientes`, `produtos`, `pedidos`, `pedido_itens`) possuem `tenant_id`.
- As entidades usam `@TenantId` do Hibernate 7. O Hibernate inclui automaticamente `tenant_id = :tenant` em `SELECT`, `UPDATE` e `DELETE`, inclusive em `findById` e navegação lazy.
- O tenant é resolvido por `TenantIdentifierResolver`, que lê o `TenantContext`.
- O `TenantContext` é preenchido por um filtro HTTP a partir do claim `tenant` do JWT de acesso e limpo no `finally`.
- Nenhum endpoint aceita tenant como entrada. O login localiza o usuário pelo e-mail global e emite o token com o tenant do próprio usuário.
- Consultas de auditoria (tabelas `_aud`) não são entidades de negócio; por isso o service de auditoria filtra explicitamente as revisões pelo tenant do contexto.
- **Segunda camada:** o `TenantAwareDataSource` executa `set_config('app.tenant_id', ..., false)` ao entregar cada conexão e limpa o valor ao devolvê-la ao pool. As policies de RLS usam esse valor, inclusive em SQL nativo. A role da aplicação não é owner, superuser nem `BYPASSRLS`; o usuário de migração é separado e ignora RLS de propósito para aplicar schema/seed.
- Detalhes, policies e modo de testar: [RLS.md](RLS.md).

**Limitação conhecida:** `@TenantId` exige que a sessão Hibernate seja criada depois do preenchimento do contexto. Por isso o filtro roda dentro da cadeia do Spring Security, antes de qualquer acesso a dados, e `spring.jpa.open-in-view` está desabilitado.

### Autenticação e autorização

- `POST /api/v1/auth/login` valida e-mail e senha (BCrypt) e cria uma família de refresh tokens.
- Claims: `sub` (id do usuário), `email`, `nome`, `tenant`, `perfis`, `tipo` (`access` ou `refresh`), `jti` e `familia` no refresh.
- Assinatura e expiração são validadas pelo `NimbusJwtDecoder` (HS256).
- O conversor de autenticação rejeita tokens cujo `tipo` não seja `access`, impedindo o uso do refresh token como credencial de API.
- `POST /api/v1/auth/refresh` rotaciona o refresh: o token atual é revogado com lock pessimista, o substituto é registrado e um novo par é emitido na mesma família. Um token já revogado caracteriza reuso e revoga toda a família.
- `POST /api/v1/auth/logout` revoga o refresh informado de forma idempotente (204). Access tokens já emitidos continuam válidos até expirar.
- Metadados persistidos em `refresh_tokens`: `jti`, família, usuário, tenant, expiração, revogação e substituto. O token em si nunca é armazenado.
- Autorização por perfil com `@PreAuthorize`:
  - `ADMIN`: leitura e escrita de clientes, produtos, pedidos e auditoria.
  - `USUARIO`: leitura de clientes/produtos, criação e leitura dos próprios pedidos do tenant; não altera cadastros nem confirma/cancela pedidos.
- O perfil é convertido em autoridade `ROLE_ADMIN` / `ROLE_USUARIO`.

### Auditoria com Hibernate Envers

- Entidades auditadas: `Cliente`, `Produto`, `Pedido` e `PedidoItem`.
- Entidade de revisão customizada `Revisao` guarda `usuario`, `tenant` e timestamp.
- `RevisaoListener` obtém o usuário do `SecurityContext` e o tenant do `TenantContext`.
- `GET /api/v1/auditoria/{entidade}/{id}` retorna o histórico de revisões (número, data/hora, usuário, tenant e tipo ADD/MOD/DEL), ordenado da mais recente para a mais antiga.
- O endpoint valida o nome da entidade contra uma lista fechada e filtra revisões pelo tenant atual.
- As tabelas `_aud` são criadas por migration Flyway, pois `ddl-auto=validate` não permite geração automática.

### Erros padronizados

- `@RestControllerAdvice` devolve `ProblemDetail` (RFC 7807) com `type`, `title`, `status`, `detail`, `instance` e propriedades específicas.
- Validação de Bean Validation devolve 400 com a lista de campos inválidos.
- Recurso inexistente no tenant devolve 404 (sem distinguir “não existe” de “existe em outro tenant”).
- Regra de negócio violada devolve 422.
- Conflito de unicidade/FK devolve 409.
- 401 e 403 são produzidos pelos handlers do Spring Security, também em `ProblemDetail`.

### Paginação, ordenação e filtro

- Parâmetros `page`, `size`, `sort` e `direction`; `size` limitado a 100.
- A lista de campos ordenáveis é uma allowlist por recurso, evitando ordenação por coluna inexistente.
- Filtros: clientes por `nome` e `ativo`; produtos por `nome`, `sku` e `ativo`; pedidos por `status` e `clienteId`.

### Mapeamento

- Manual, em classes `@Component` por funcionalidade. Sem MapStruct, para manter o template sem geração de código e com depuração simples.

## Modelo de dados

```mermaid
erDiagram
    TENANTS ||--o{ USUARIOS : possui
    TENANTS ||--o{ CLIENTES : possui
    TENANTS ||--o{ PRODUTOS : possui
    TENANTS ||--o{ PEDIDOS : possui
    CLIENTES ||--o{ PEDIDOS : realiza
    PEDIDOS ||--o{ PEDIDO_ITENS : contem
    PRODUTOS ||--o{ PEDIDO_ITENS : referencia
    REVISAO ||--o{ CLIENTE_AUD : registra
    REVISAO ||--o{ PRODUTO_AUD : registra
    REVISAO ||--o{ PEDIDO_AUD : registra
    REVISAO ||--o{ PEDIDO_ITEM_AUD : registra
```

- Chaves primárias `bigint identity`.
- `tenants.codigo` é o identificador textual usado em `tenant_id` (ex.: `tenant-alfa`).
- Unicidades sempre compostas com `tenant_id`: e-mail/documento de cliente e SKU de produto.
- Índices compostos iniciam por `tenant_id` para casar com o filtro automático do Hibernate.

## Fluxo de uma requisição autenticada

1. O cliente envia `Authorization: Bearer <access token>`.
2. Spring Security valida assinatura e expiração e monta as autoridades a partir de `perfis`.
3. `TenantFilter` copia o claim `tenant` para o `TenantContext`.
4. O controller valida a entrada e chama o service.
5. O service abre a transação; o `TenantAwareDataSource` configura `app.tenant_id` na conexão e o `TenantIdentifierResolver` entrega o tenant ao Hibernate.
6. O Hibernate aplica `@TenantId`; o PostgreSQL aplica as policies de RLS como segunda camada.
7. Se houver alteração, o Envers grava a revisão com usuário e tenant.
8. O DTO de resposta é montado manualmente e serializado.
9. Ao devolver a conexão ao pool, o wrapper limpa `app.tenant_id`; o filtro limpa o `TenantContext` no `finally`.

## Operação

- Flyway versionado em `src/main/resources/db/migration`.
- Seed de demonstração em `src/main/resources/db/dev` (repeatable), carregado apenas no perfil `dev`.
- Dockerfile multi-stage com camadas do jar, usuário não-root e healthcheck do Actuator.
- Compose com PostgreSQL 17, healthchecks e volume.
- CI executa `mvnw verify` (Testcontainers usa o Docker do runner) e build da imagem.

## Evoluções conscientemente fora do escopo

- Revogação imediata de access tokens (blocklist), mantendo o modelo stateless.
- Testes de contrato e testes de carga.
- Observabilidade distribuída (OpenTelemetry) e métricas de negócio.
- Migração do PostgreSQL 17 para o 18 após nova rodada de testes.
- Rotação automatizada da senha da role `enterprise_app` em produção (recomendado usar secret manager e `ALTER ROLE`).
