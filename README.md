# Spring Boot Enterprise Template

[![CI](https://github.com/vieira-tg/spring-boot-enterprise-template/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/vieira-tg/spring-boot-enterprise-template/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-brightgreen)
![License](https://img.shields.io/badge/license-MIT-blue)

**English summary:** A production-oriented reference REST API built with Java 21 and Spring Boot 4.2, demonstrating multi-tenant isolation with Hibernate 7 and PostgreSQL Row Level Security, rotating JWT refresh tokens, role-based authorization, Envers auditing, RFC 7807 error responses, Flyway migrations, Testcontainers integration tests and containerized deployment.

---

## Visão geral

Template de referência de uma API REST corporativa **multi-tenant**, com domínio 100% fictício: **Cliente**, **Produto** e **Pedido**. O objetivo é mostrar, em um repositório pequeno e executável, decisões comuns de sistemas corporativos sem acoplar o código a nenhuma empresa real.

O que está implementado:

- Isolamento de dados por tenant com `@TenantId` do Hibernate 7 **e** Row Level Security no PostgreSQL, como defesa em profundidade.
- Login com access token e refresh token JWT, assinatura e expiração validadas.
- Rotação de refresh token com detecção de reuso e revogação da família de tokens.
- Autorização por perfil (`ADMIN` e `USUARIO`) com `@PreAuthorize`.
- CRUD de clientes e produtos com paginação, ordenação e filtros.
- Pedidos com cálculo de total, validação de itens e transições de status.
- Auditoria de alterações com Hibernate Envers e endpoint de histórico.
- Erros padronizados com `ProblemDetail` (RFC 7807).
- Migrations Flyway versionadas, incluindo tabelas `_aud` e roles separadas para aplicação e migração.
- Testes unitários e de integração com PostgreSQL real via Testcontainers.
- Dockerfile multi-stage, Docker Compose, healthchecks e CI no GitHub Actions.

> **Nota de versão:** o projeto usa **Spring Boot 4.2.0**, release estável de 19/11/2026, com Spring Framework 7.1, Spring Security 7.2, Hibernate 7.4, Jackson 3 e Testcontainers 2.0. A linha 4.2 recebe patches OSS até dezembro de 2027. Consulte [CONTEXT.md](CONTEXT.md) para as versões exatas verificadas.

## Stack e versões verificadas

Versões conferidas no Maven Central e na documentação oficial em **28/11/2026**:

| Componente | Versão | Origem |
|---|---|---|
| Java | 21 (Temurin) | requisito do projeto |
| Maven | 3.9.9 | Maven Wrapper |
| Spring Boot | 4.2.0 | release estável de 19/11/2026 |
| Spring Web MVC / Data JPA / Security | gerenciados pelo Boot | Spring Framework 7.1.0 / Security 7.2.0 |
| Hibernate ORM + Envers | 7.4.15.Final | gerenciado pelo Boot |
| Jackson | 3.1.8 | `tools.jackson` (Jackson 3) |
| PostgreSQL | 17-alpine | imagem do Compose e dos testes |
| Flyway | 12.11.0 | gerenciado pelo Boot |
| springdoc-openapi | 3.2.1 | release compilada sobre Boot 4.2.0 |
| Testcontainers | 2.0.5 | gerenciado pelo Boot |
| JUnit | 6.1.3 | `spring-boot-starter-webmvc-test` |

O PostgreSQL 17 foi escolhido por ser uma versão estável, suportada pelo driver e pelo Flyway 12, e já validada nos testes. A imagem é a mesma no Compose e nos testes, evitando divergência entre ambientes. O PostgreSQL 18 pode ser avaliado em uma evolução separada, com nova rodada de testes.

## Arquitetura

```mermaid
flowchart LR
    U[Cliente HTTP] -->|Bearer JWT| SEC[Spring Security]
    SEC --> TF[TenantFilter]
    TF --> C[Controllers REST]
    C --> S[Services]
    S --> R[Repositories Spring Data]
    R --> H[Hibernate 7 + @TenantId]
    H --> PG[(PostgreSQL 17 + RLS)]
    S --> EN[Hibernate Envers]
    EN --> PG
    C --> D[DTOs record]
    A[AuthController] --> JWT[Nimbus JWT]
    JWT --> U
```

Fluxo resumido:

1. O login valida e-mail/senha (BCrypt), cria uma família de refresh e emite os tokens com os claims `sub`, `email`, `nome`, `tenant`, `perfis`, `tipo`, `jti` e `familia`.
2. Em cada requisição, o Spring Security valida assinatura e expiração e rejeita refresh tokens como credencial de API.
3. O `TenantFilter` copia o claim `tenant` para o `TenantContext` e o limpa no `finally`.
4. O `TenantAwareDataSource` publica o tenant como `app.tenant_id` na conexão; o `TenantIdentifierResolver` entrega o mesmo valor ao Hibernate, que aplica `@TenantId`.
5. O PostgreSQL aplica as policies de RLS como segunda camada; o Envers grava a revisão com usuário e tenant.
6. O refresh é rotacionado; reuso de token revogado derruba a família inteira.
7. Erros saem em `ProblemDetail`; respostas de sucesso usam DTOs `record`.

Detalhes e justificativas completas: [ARCHITECTURE.md](ARCHITECTURE.md). RLS explicado passo a passo: [RLS.md](RLS.md). Regras para evolução: [AI_RULES.md](AI_RULES.md).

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
| POST | `/api/v1/auth/refresh` | público | rotação do refresh token e novo par |
| POST | `/api/v1/auth/logout` | público | revoga o refresh token informado |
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
  "expiresIn": 900,
  "refreshExpiresIn": 604800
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

### 8. Rotação e revogação de refresh token

Cada refresh token só pode ser usado uma vez. A renovação revoga o token atual, aponta o substituto e emite outro token da mesma família. Se um token antigo for reapresentado, toda a família é revogada.

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/refresh \
  -H 'Content-Type: application/json' \
  -d "{\"refreshToken\":\"$REFRESH_TOKEN\"}"
```

Logout (204, idempotente):

```bash
curl -s -o /dev/null -w '%{http_code}\n' -X POST http://localhost:8080/api/v1/auth/logout \
  -H 'Content-Type: application/json' \
  -d "{\"refreshToken\":\"$REFRESH_TOKEN\"}"
```

O access token já emitido continua válido até expirar; a revogação atua sobre a renovação da sessão.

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
export DB_APP_USER=enterprise_app
export DB_APP_PASSWORD=enterprise_app
export DB_MIGRATION_USER=enterprise
export DB_MIGRATION_PASSWORD=enterprise
export JWT_SECRET='ZGV2LW9ubHktc3ByaW5nLWJvb3QtZW50ZXJwcmlzZS10ZW1wbGF0ZS1zZWNyZXQtMzJieXRlcw=='
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

No Windows, use `mvnw.cmd` e defina as variáveis com `$env:NOME='valor'`.

A aplicação conecta como `enterprise_app`; o Flyway conecta como a conta administrativa para aplicar V1–V6 e criar a role/policies. Em um banco já migrado, trocar `DB_APP_PASSWORD` exige `ALTER ROLE enterprise_app PASSWORD ...` (a V6 não reexecuta).

## Segredos e configuração de ambiente

- **Nenhum segredo real está versionado.** O `.env` é ignorado pelo Git; o `.env.example` contém apenas valores fictícios de desenvolvimento.
- `JWT_SECRET` é obrigatório em runtime e deve ter pelo menos 32 bytes após o decode Base64. Gere um novo valor com `openssl rand -base64 48` (ou `[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))` no PowerShell).
- O Compose possui um `JWT_SECRET` padrão **somente para desenvolvimento**, permitindo `docker compose up` sem criação de arquivo. Em qualquer ambiente real, defina `JWT_SECRET` no `.env` ou no secret manager; nunca reaproveite o valor de exemplo.
- `DB_APP_PASSWORD` é a senha da role de aplicação criada pela V6. `DB_MIGRATION_PASSWORD` pertence à conta administrativa usada apenas pelo Flyway. Em produção, gerencie ambas fora do repositório e rotacione periodicamente.
- Trocar `DB_APP_PASSWORD` depois que a V6 já foi aplicada exige um `ALTER ROLE enterprise_app PASSWORD ...`; recriar o volume só é aceitável em desenvolvimento.

## Testes

```bash
./mvnw test      # 16 testes unitários (pedido, refresh e wrapper de tenant)
./mvnw verify    # unitários + 31 testes de integração com Testcontainers
```

Os testes de integração sobem um **PostgreSQL 17 real** em container, sem H2, e cobrem:

- login, rotação de refresh, reuso, logout, token expirado e ausência de token (401);
- perfil sem permissão (403);
- isolamento entre tenants em clientes, produtos, pedidos, auditoria e no próprio banco (RLS);
- cálculo e regras de negócio de pedidos;
- criação, alteração e exclusão com revisões Envers, usuário e tenant corretos;
- pelo menos um teste de integração por controller: `Auth`, `Cliente`, `Produto`, `Pedido` e `Auditoria`;
- prova de que a aplicação conecta como `enterprise_app` sem BYPASSRLS e que leitura/escrita cruzada é bloqueada pelo PostgreSQL.

Requisito: Docker em execução. O Testcontainers reutiliza um único container por JVM para acelerar a suíte.

> **Estado desta rodada:** os 16 unitários passaram; os 31 ITs ficaram pendentes porque o Docker Desktop apresentou `500 InternalServerError` no named pipe. A cobertura completa será atualizada na rodada manual registrada em [PENDENCIAS_TESTES_MANUAIS.md](PENDENCIAS_TESTES_MANUAIS.md).

## Métricas do projeto

Medições de **28/11/2026** (commit desta rodada; ITs pendentes de execução manual):

| Métrica | Valor |
|---|---|
| Testes unitários verdes | 16 |
| Testes de integração na suíte | 31 (execução pendente) |
| Cobertura unitária de linhas | 27,09% (não inclui ITs) |
| Cobertura unitária de branches | 25,00% |
| Classes Java analisadas | 71 |
| Endpoints HTTP | 20 |
| Migrations Flyway | 6 |
| Jobs de CI | 2 (testes + imagem Docker) |

A cobertura de 27% é **apenas a fatia executada sem Docker** e não representa a cobertura final; o `mvn verify` completo com Testcontainers gera o relatório em `target/site/jacoco/` e atualizará esta tabela. O CI publica esse diretório como artefato `jacoco-report`.

## Migrations e seed

```
src/main/resources/db/migration
├── V1__cria_tenants_e_usuarios.sql
├── V2__cria_clientes_e_produtos.sql
├── V3__cria_pedidos_e_itens.sql
├── V4__cria_tabelas_auditoria.sql
├── V5__cria_refresh_tokens.sql
└── V6__habilita_rls.sql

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
| Rotação com família e detecção de reuso | Um token vazado só pode ser usado uma vez; o reuso revoga a família inteira. |
| Envers + revisão customizada | Histórico confiável com usuário e tenant, sem tabela de log manual. |
| Filtro explícito no histórico | As tabelas `_aud` não são entidades de negócio e não recebem `@TenantId`. |
| `ProblemDetail` | Contrato de erro único, legível por clientes e alinhado à RFC 7807. |
| Flyway + `validate` | Schema versionado e reprodutível; falha cedo em divergência. |
| RLS com role separada | Defesa em profundidade: mesmo uma consulta SQL sem filtro respeita o tenant. |
| PostgreSQL 17 | Versão estável, suportada pelo Flyway 12 e validada nos testes. |
| Seed repeatable e idempotente | Demonstração pronta sem duplicar dados em reexecuções. |
| JaCoCo + Dependabot | Relatório de cobertura no build/CI e atualizações semanais de Maven, Actions e Docker. |

### Limitações conscientes

- Access tokens emitidos não podem ser revogados antes de expirar; a revogação atua sobre o refresh.
- O histórico retorna metadados da revisão, não um diff campo a campo.
- RLS depende do usuário de aplicação não ser owner/superuser; o usuário de migração bypassa as políticas de propósito.
- O PostgreSQL 17 é a versão validada; uma eventual subida para PostgreSQL 18 exige nova rodada de testes.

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
│   ├── seguranca/          # JWT, login, refresh rotativo, logout e autorização
│   └── tenant/             # TenantContext, filtro, resolver e DataSource com RLS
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
├── CURRENT_TASK.md
├── RLS.md
└── PENDENCIAS_TESTES_MANUAIS.md
```

## CI

O workflow `.github/workflows/ci.yml` executa em push para `main` e pull requests:

1. Java 21 + cache do Maven;
2. `./mvnw -B verify` com testes unitários e Testcontainers;
3. publicação do relatório JaCoCo como artefato;
4. build da imagem Docker.

O badge no topo reflete o status do workflow. O Dependabot está configurado para Maven, GitHub Actions e Docker em `.github/dependabot.yml`.

## Definição de pronto

- [x] API, migrations, multi-tenancy, JWT, rotação de refresh, RLS, auditoria e testes automatizados implementados.
- [x] README com diagrama, curl, Swagger, decisões, métricas e estrutura.
- [x] Nenhum segredo real versionado.
- [x] Domínio e dados 100% fictícios.
- [ ] Revalidar `docker compose up --build` após Boot 4/RLS (ver checklist manual).
- [ ] Reexecutar `./mvnw verify` com Testcontainers em ambiente Docker saudável.
- [ ] Reexecutar o CI remoto após o push final.

> O checklist completo de validações manuais está em [PENDENCIAS_TESTES_MANUAIS.md](PENDENCIAS_TESTES_MANUAIS.md).

## Licença

MIT. Consulte [LICENSE](LICENSE).
