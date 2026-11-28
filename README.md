# Spring Boot Enterprise Template

[![CI](https://github.com/vieira-tg/spring-boot-enterprise-template/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/vieira-tg/spring-boot-enterprise-template/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.16-brightgreen)
![License](https://img.shields.io/badge/license-MIT-blue)

**English summary:** A production-oriented reference REST API built with Java 21 and Spring Boot 3.5, demonstrating multi-tenant isolation with Hibernate 6, JWT authentication, role-based authorization, Envers auditing, RFC 7807 error responses, Flyway migrations, Testcontainers integration tests and containerized deployment.

---

## Visão geral

Template de referência de uma API REST corporativa **multi-tenant**, com domínio 100% fictício: **Cliente**, **Produto** e **Pedido**. O objetivo é mostrar, em um repositório pequeno e executável, decisões comuns de sistemas corporativos sem acoplar o código a nenhuma empresa real.

O que está implementado:

- Isolamento de dados por tenant com `@TenantId` do Hibernate 6.
- Login com access token e refresh token JWT, assinatura e expiração validadas.
- Autorização por perfil (`ADMIN` e `USUARIO`) com `@PreAuthorize`.
- CRUD de clientes e produtos com paginação, ordenação e filtros.
- Pedidos com cálculo de total, validação de itens e transições de status.
- Auditoria de alterações com Hibernate Envers e endpoint de histórico.
- Erros padronizados com `ProblemDetail` (RFC 7807).
- Migrations Flyway versionadas, incluindo tabelas `_aud`.
- Testes unitários e de integração com PostgreSQL real via Testcontainers.
- Dockerfile multi-stage, Docker Compose, healthchecks e CI no GitHub Actions.

> **Nota de versão:** o projeto fixa **Spring Boot 3.5.16**, a última release da linha 3.x (25/06/2026). A linha 3.5 está em suporte comercial desde 30/06/2026. A migração para Spring Boot 4.x é o próximo passo natural; a decisão está registrada em [ARCHITECTURE.md](ARCHITECTURE.md).

## Stack e versões verificadas

Versões conferidas no Maven Central e na documentação oficial em **28/11/2026**:

| Componente | Versão | Origem |
|---|---|---|
| Java | 21 (Temurin) | requisito do projeto |
| Maven | 3.9.9 | Maven Wrapper |
| Spring Boot | 3.5.16 | última linha 3.x |
| Spring Web / Data JPA / Security | gerenciados pelo Boot | Spring Framework 6.2.19 / Security 6.5.11 |
| Hibernate ORM + Envers | 6.6.53.Final | gerenciado pelo Boot |
| PostgreSQL | 17-alpine | imagem do Compose e dos testes |
| Flyway | 11.7.2 | gerenciado pelo Boot |
| springdoc-openapi | 2.10.1 | release compilada sobre Boot 3.5.16 |
| Testcontainers | 1.21.4 | gerenciado pelo Boot |
| JUnit | 5 | `spring-boot-starter-test` |

O PostgreSQL 17 foi escolhido porque o Flyway 11.7.2, versão gerenciada pelo Boot 3.5.16, não declara suporte oficial ao PostgreSQL 18. A imagem é a mesma no Compose e nos testes, evitando divergência entre ambientes.

## Arquitetura

```mermaid
flowchart LR
    U[Cliente HTTP] -->|Bearer JWT| SEC[Spring Security]
    SEC --> TF[TenantFilter]
    TF --> C[Controllers REST]
    C --> S[Services]
    S --> R[Repositories Spring Data]
    R --> H[Hibernate 6 + @TenantId]
    H --> PG[(PostgreSQL 17)]
    S --> EN[Hibernate Envers]
    EN --> PG
    C --> D[DTOs record]
    A[AuthController] --> JWT[Nimbus JWT]
    JWT --> U
```

Fluxo resumido:

1. O login valida e-mail/senha (BCrypt) e emite os tokens com os claims `sub`, `email`, `nome`, `tenant`, `perfis` e `tipo`.
2. Em cada requisição, o Spring Security valida assinatura e expiração e rejeita refresh tokens como credencial de API.
3. O `TenantFilter` copia o claim `tenant` para o `TenantContext` e o limpa no `finally`.
4. O `TenantIdentifierResolver` entrega o tenant ao Hibernate, que aplica `tenant_id` em todas as operações das entidades de negócio.
5. O Envers grava a revisão com usuário (do JWT) e tenant (do contexto).
6. Erros saem em `ProblemDetail`; respostas de sucesso usam DTOs `record`.

Detalhes e justificativas completas: [ARCHITECTURE.md](ARCHITECTURE.md). Regras para evolução: [AI_RULES.md](AI_RULES.md).

## Como rodar com Docker

Pré-requisitos: Docker com Compose.

```bash
docker compose up --build
```

Isso sobe o PostgreSQL 17, aplica as migrations, carrega o seed do perfil `dev`, inicia a aplicação e aguarda os healthchecks. Não é necessário criar banco nem rodar script manual.

- API: <http://localhost:8080>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>
- Health: <http://localhost:8080/actuator/health>

Para customizar portas, senha ou chave JWT:

```bash
cp .env.example .env
# edite o .env e depois:
docker compose up --build
```

O Compose possui valores padrão **apenas de desenvolvimento** para subir sem `.env`. Em qualquer ambiente real, defina `JWT_SECRET` com uma chave Base64 de pelo menos 32 bytes e troque as credenciais do banco.

Para encerrar:

```bash
docker compose down          # mantém o volume do banco
docker compose down -v       # remove também os dados
```

## Usuários de demonstração

Senha de todos: **`Senha@123`**. O seed é carregado **somente no perfil `dev`**.

| E-mail | Perfil | Tenant |
|---|---|---|
| `admin@alfa.exemplo.com` | ADMIN | `tenant-alfa` |
| `usuario@alfa.exemplo.com` | USUARIO | `tenant-alfa` |
| `admin@beta.exemplo.com` | ADMIN | `tenant-beta` |
| `usuario@beta.exemplo.com` | USUARIO | `tenant-beta` |

Também são criados clientes e produtos fictícios nos dois tenants.

## Endpoints

| Método | Caminho | Perfis | Descrição |
|---|---|---|---|
| POST | `/api/v1/auth/login` | público | login e emissão do par de tokens |
| POST | `/api/v1/auth/refresh` | público | renovação do par de tokens |
| GET | `/api/v1/auth/me` | autenticado | dados do usuário atual |
| GET | `/api/v1/clientes` | ADMIN, USUARIO | listagem paginada e filtrada |
| GET | `/api/v1/clientes/{id}` | ADMIN, USUARIO | detalhe |
| POST | `/api/v1/clientes` | ADMIN | criação |
| PUT | `/api/v1/clientes/{id}` | ADMIN | atualização |
| DELETE | `/api/v1/clientes/{id}` | ADMIN | exclusão |
| GET | `/api/v1/produtos` | ADMIN, USUARIO | listagem paginada e filtrada |
| GET | `/api/v1/produtos/{id}` | ADMIN, USUARIO | detalhe |
| POST | `/api/v1/produtos` | ADMIN | criação |
| PUT | `/api/v1/produtos/{id}` | ADMIN | atualização |
| DELETE | `/api/v1/produtos/{id}` | ADMIN | exclusão |
| GET | `/api/v1/pedidos` | ADMIN, USUARIO | listagem por status/cliente |
| GET | `/api/v1/pedidos/{id}` | ADMIN, USUARIO | detalhe com itens |
| POST | `/api/v1/pedidos` | ADMIN, USUARIO | criação com total calculado no servidor |
| POST | `/api/v1/pedidos/{id}/confirmar` | ADMIN | confirma pedido aberto |
| POST | `/api/v1/pedidos/{id}/cancelar` | ADMIN | cancela pedido aberto |
| GET | `/api/v1/auditoria/{entidade}/{id}` | ADMIN | histórico de revisões |
| GET | `/actuator/health` | público | healthcheck |

`{entidade}` aceita `clientes`, `produtos` ou `pedidos`.

Parâmetros de listagem: `page`, `size` (1–100), `sort`, `direction` (`ASC`/`DESC`). A ordenação é validada por allowlist em cada recurso.

## Exemplos de uso com curl

### 1. Login

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@alfa.exemplo.com","senha":"Senha@123"}'
```

Resposta (tokens abreviados):

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "refreshToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

```bash
export TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@alfa.exemplo.com","senha":"Senha@123"}' | jq -r .accessToken)
```

### 2. Criar cliente

```bash
curl -i -X POST http://localhost:8080/api/v1/clientes \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "nome": "Cliente Exemplo Ltda",
    "email": "cliente.exemplo@exemplo.com",
    "documento": "55.555.555/0001-55",
    "ativo": true
  }'
```

Resposta `201 Created` com `Location: /api/v1/clientes/{id}`:

```json
{
  "id": 7,
  "nome": "Cliente Exemplo Ltda",
  "email": "cliente.exemplo@exemplo.com",
  "documento": "55.555.555/0001-55",
  "ativo": true,
  "criadoEm": "2026-11-28T22:10:00Z",
  "atualizadoEm": "2026-11-28T22:10:00Z"
}
```

### 3. Criar produto

```bash
curl -i -X POST http://localhost:8080/api/v1/produtos \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "nome": "Teclado Mecânico",
    "descricao": "Teclado ABNT2 com switches lineares",
    "preco": 349.90,
    "sku": "TEC-001",
    "ativo": true
  }'
```

### 4. Criar pedido

O corpo aceita apenas `clienteId`, `observacao` e itens com `produtoId`/`quantidade`. **Preço e total nunca vêm do cliente.**

```bash
curl -i -X POST http://localhost:8080/api/v1/pedidos \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "clienteId": 7,
    "observacao": "Pedido de demonstração",
    "itens": [
      {"produtoId": 1, "quantidade": 2},
      {"produtoId": 2, "quantidade": 1}
    ]
  }'
```

```json
{
  "id": 1,
  "clienteId": 7,
  "clienteNome": "Cliente Exemplo Ltda",
  "status": "ABERTO",
  "valorTotal": 109.70,
  "observacao": "Pedido de demonstração",
  "itens": [
    {"produtoId": 1, "produtoNome": "Caneca de Cerâmica", "quantidade": 2, "precoUnitario": 29.90, "subtotal": 59.80},
    {"produtoId": 2, "produtoNome": "Caderno Executivo", "quantidade": 1, "precoUnitario": 49.90, "subtotal": 49.90}
  ],
  "criadoEm": "2026-11-28T22:12:00Z",
  "atualizadoEm": "2026-11-28T22:12:00Z"
}
```

### 5. Listar com paginação e filtro

```bash
curl -s "http://localhost:8080/api/v1/pedidos?status=ABERTO&page=0&size=10&sort=criadoEm&direction=DESC" \
  -H "Authorization: Bearer $TOKEN"
```

### 6. Confirmar pedido (ADMIN)

```bash
curl -s -X POST http://localhost:8080/api/v1/pedidos/1/confirmar \
  -H "Authorization: Bearer $TOKEN"
```

### 7. Histórico de auditoria

```bash
curl -s http://localhost:8080/api/v1/auditoria/pedidos/1 \
  -H "Authorization: Bearer $TOKEN"
```

```json
[
  {
    "entidade": "Pedido",
    "entidadeId": 1,
    "numeroRevisao": 12,
    "dataHora": "2026-11-28T22:13:00Z",
    "usuario": "admin@alfa.exemplo.com",
    "tenant": "tenant-alfa",
    "tipoAlteracao": "MOD"
  },
  {
    "entidade": "Pedido",
    "entidadeId": 1,
    "numeroRevisao": 11,
    "dataHora": "2026-11-28T22:12:00Z",
    "usuario": "admin@alfa.exemplo.com",
    "tenant": "tenant-alfa",
    "tipoAlteracao": "ADD"
  }
]
```

### 8. Refresh token

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/refresh \
  -H 'Content-Type: application/json' \
  -d "{\"refreshToken\":\"$REFRESH_TOKEN\"}"
```

Respostas de erro seguem RFC 7807:

```json
{
  "type": "https://api.exemplo.com/erros/acesso-negado",
  "title": "Acesso negado",
  "status": 403,
  "detail": "Você não tem permissão para acessar este recurso.",
  "instance": "/api/v1/clientes"
}
```

## Como rodar localmente (sem Docker para a aplicação)

Suba apenas o PostgreSQL:

```bash
docker compose up -d postgres
```

Defina as variáveis e rode com o perfil `dev`:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/enterprise
export DB_USER=enterprise
export DB_PASSWORD=enterprise
export JWT_SECRET='ZGV2LW9ubHktc3ByaW5nLWJvb3QtZW50ZXJwcmlzZS10ZW1wbGF0ZS1zZWNyZXQtMzJieXRlcw=='
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

No Windows, use `mvnw.cmd` e defina as variáveis com `$env:NOME='valor'`.

## Testes

```bash
./mvnw test      # 10 testes unitários das regras de pedido
./mvnw verify    # unitários + 24 testes de integração com Testcontainers
```

Os testes de integração sobem um **PostgreSQL 17 real** em container, sem H2, e cobrem:

- login, refresh token, token expirado, ausência de token (401);
- perfil sem permissão (403);
- isolamento entre tenants em clientes, produtos, pedidos e auditoria;
- cálculo e regras de negócio de pedidos;
- criação, alteração e exclusão com revisões Envers, usuário e tenant corretos;
- pelo menos um teste de integração por controller: `Auth`, `Cliente`, `Produto`, `Pedido` e `Auditoria`.

Requisito: Docker em execução. O Testcontainers reutiliza um único container por JVM para acelerar a suíte.

## Migrations e seed

```
src/main/resources/db/migration
├── V1__cria_tenants_e_usuarios.sql
├── V2__cria_clientes_e_produtos.sql
├── V3__cria_pedidos_e_itens.sql
└── V4__cria_tabelas_auditoria.sql

src/main/resources/db/dev
└── R__seed_dev.sql        # apenas perfil dev
```

- `spring.jpa.hibernate.ddl-auto=validate`: o Hibernate nunca altera o schema.
- As tabelas `_aud` são criadas por migration, inclusive a sequence `revisoes_seq` usada pelo Envers.
- Chaves estrangeiras de pedidos e itens são **compostas com `tenant_id`**, impedindo referências cruzadas entre tenants também no banco.
- Índices de negócio começam por `tenant_id`.

## Decisões de arquitetura

| Decisão | Motivo |
|---|---|
| Multi-tenancy por coluna + `@TenantId` | Menor complexidade operacional que schema/database por tenant e isolamento automático em leitura/escrita. |
| Tenant somente do JWT | Elimina a possibilidade de um cliente escolher o tenant por parâmetro/header/body. |
| `open-in-view=false` | Evita sessão Hibernate aberta na camada web e garante que o tenant já esteja definido ao abrir a sessão. |
| DTOs `record` + mapper manual | Nenhuma entidade JPA vira JSON; mapeamento explícito, sem MapStruct. |
| JWT stateless com HS256 | Simples de operar e demonstrar; segredo apenas em variável de ambiente. |
| Refresh token com claim `tipo` | Impede que o token de maior duração autentique chamadas de negócio. |
| Envers + revisão customizada | Histórico confiável com usuário e tenant, sem tabela de log manual. |
| Filtro explícito no histórico | As tabelas `_aud` não são entidades de negócio e não recebem `@TenantId`. |
| `ProblemDetail` | Contrato de erro único, legível por clientes e alinhado à RFC 7807. |
| Flyway + `validate` | Schema versionado e reprodutível; falha cedo em divergência. |
| PostgreSQL 17 | Compatibilidade declarada com o Flyway gerenciado pelo Boot 3.5.16. |
| Seed repeatable e idempotente | Demonstração pronta sem duplicar dados em reexecuções. |

### Limitações conscientes

- Refresh tokens não possuem rotação/revogação com blocklist; são stateless até expirar.
- Não há Row Level Security no PostgreSQL; o isolamento é aplicado pela aplicação.
- O histórico retorna metadados da revisão, não um diff campo a campo.
- A linha Spring Boot 3.5 está em suporte comercial; a evolução recomendada é Spring Boot 4.x.

## Estrutura de pastas

```text
.
├── .github/workflows/ci.yml
├── .mvn/wrapper/
├── src/main/java/com/example/enterprise
│   ├── auditoria/          # revisão Envers, listener, service e controller
│   ├── cliente/            # entidade, repository, service, mapper, DTOs e controller
│   ├── comum/              # ProblemDetail, exceções e paginação
│   ├── config/             # OpenAPI
│   ├── pedido/             # pedido, itens, regras de negócio e controller
│   ├── produto/            # catálogo de produtos
│   ├── seguranca/          # JWT, login, refresh e autorização
│   └── tenant/             # TenantContext, filtro e resolver do Hibernate
├── src/main/resources
│   ├── db/migration/       # migrations versionadas
│   ├── db/dev/             # seed do perfil dev
│   ├── application.yml
│   └── application-dev.yml
├── src/test/java/com/example/enterprise
│   ├── suporte/            # base Testcontainers
│   ├── auditoria/
│   ├── cliente/
│   ├── pedido/
│   ├── produto/
│   └── seguranca/
├── Dockerfile
├── docker-compose.yml
├── pom.xml
├── AI_RULES.md
├── ARCHITECTURE.md
├── CONTEXT.md
└── CURRENT_TASK.md
```

## CI

O workflow `.github/workflows/ci.yml` executa em push para `main` e pull requests:

1. Java 21 + cache do Maven;
2. `./mvnw -B verify` com testes unitários e Testcontainers;
3. build da imagem Docker.

O badge no topo reflete o status do workflow.

## Definição de pronto

- [x] `docker compose up --build` sobe PostgreSQL e aplicação sem passo manual.
- [x] `./mvnw verify` passa (unitários + integração).
- [x] CI configurado para build, testes e imagem.
- [x] README com diagrama, curl, Swagger, decisões e estrutura.
- [x] Swagger UI em `/swagger-ui.html`.
- [x] Nenhum segredo real versionado.
- [x] Domínio e dados 100% fictícios.

## Licença

MIT. Consulte [LICENSE](LICENSE).
