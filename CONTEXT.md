# CONTEXT.md

Documento vivo com o estado do projeto, versões verificadas e decisões operacionais.

## Estado atual

- Repositório público de portfólio: `spring-boot-enterprise-template`.
- Domínio fictício: Cliente, Produto e Pedido.
- Branch principal: `main`.
- Implementação concluída: multi-tenancy, JWT, autorização, CRUDs, pedidos, auditoria, testes, Docker, Compose, CI e documentação.
- Build local validado com `./mvnw verify` (10 testes unitários + 24 de integração).
- `docker compose up --build` validado com login, criação de cliente/produto/pedido, listagem, auditoria e OpenAPI.

## Versões verificadas em 28/11/2026

| Componente | Versão | Observação |
|---|---|---|
| Java | 21 (Temurin) | requisito do projeto |
| Maven | 3.9.9 | wrapper gerado com a mesma versão |
| Spring Boot | 3.5.16 | última release 3.x, publicada em 25/06/2026; linha em suporte comercial desde 30/06/2026 |
| Spring Framework | 6.2.19 | gerenciado pelo Boot 3.5.16 |
| Spring Security | 6.5.11 | gerenciado pelo Boot 3.5.16 |
| Hibernate ORM | 6.6.53.Final | gerenciado pelo Boot 3.5.16 |
| Flyway | 11.7.2 | gerenciado pelo Boot 3.5.16 |
| Testcontainers | 1.21.4 | gerenciado pelo Boot 3.5.16 |
| Driver PostgreSQL | 42.7.11 | gerenciado pelo Boot 3.5.16 |
| springdoc-openapi | 2.10.1 | release compilada sobre Spring Boot 3.5.16 |
| PostgreSQL (imagem) | 17-alpine | Flyway 11.7.2 não declara suporte oficial ao PG 18; PG 17 reduz risco |

## Por que Spring Boot 3.5.16 mesmo estando EOL?

O requisito do projeto é Java 21 com a última linha 3.x. A 3.5 é a última linha 3.x e a 3.5.16 é a última release OSS. O README e `ARCHITECTURE.md` registram essa condição e indicam Spring Boot 4.x como próximo passo. Fixar uma versão antiga “estável” (3.4 ou anterior) seria pior em segurança.

## Comandos

```bash
./mvnw test           # 10 testes unitários
./mvnw verify         # unitários + 24 de integração (exige Docker)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
docker compose up --build
docker compose down -v
```

No Windows: `mvnw.cmd`.

## Variáveis de ambiente

| Variável | Padrão local | Uso |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/enterprise` | conexão JDBC |
| `DB_USER` | `enterprise` | usuário do banco |
| `DB_PASSWORD` | `enterprise` | senha do banco (dev) |
| `JWT_SECRET` | obrigatório | chave HMAC em Base64, mínimo 32 bytes |
| `JWT_ACCESS_TTL` | `15m` | validade do access token |
| `JWT_REFRESH_TTL` | `7d` | validade do refresh token |
| `SERVER_PORT` | `8080` | porta HTTP |
| `APP_PORT` | `8080` | porta publicada no Compose |
| `DB_PORT` | `5432` | porta publicada do PostgreSQL no Compose |

## Usuários de demonstração (perfil dev)

Senha de todos: `Senha@123`.

| E-mail | Perfil | Tenant |
|---|---|---|
| `admin@alfa.exemplo.com` | ADMIN | `tenant-alfa` |
| `usuario@alfa.exemplo.com` | USUARIO | `tenant-alfa` |
| `admin@beta.exemplo.com` | ADMIN | `tenant-beta` |
| `usuario@beta.exemplo.com` | USUARIO | `tenant-beta` |

## Endpoints

- `POST /api/v1/auth/login`
- `POST /api/v1/auth/refresh`
- `GET /api/v1/auth/me`
- `/api/v1/clientes`
- `/api/v1/produtos`
- `/api/v1/pedidos`
- `GET /api/v1/auditoria/{entidade}/{id}`
- `GET /actuator/health`
- `/swagger-ui.html`

## Decisões pendentes / próximas evoluções

- Rotação de refresh token com `jti` e blocklist.
- Cobertura de código no CI.
- Migração planejada para Spring Boot 4.x.
- Possível adoção de RLS no PostgreSQL como defesa em profundidade.
