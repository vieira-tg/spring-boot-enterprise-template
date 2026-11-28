# CONTEXT.md

Documento vivo com o estado do projeto, versões verificadas e decisões operacionais.

## Estado atual

- Repositório público de portfólio: `spring-boot-enterprise-template`.
- Domínio fictício: Cliente, Produto e Pedido.
- Branch principal: `main`.
- Implementação concluída: multi-tenancy (Hibernate + RLS), JWT com rotação de refresh, autorização, CRUDs, pedidos, auditoria, testes, Docker, Compose, CI e documentação.
- Spring Boot 4.2.0 validado com `./mvnw clean verify`: 34 testes (10 unitários + 24 ITs) antes da rotação de refresh.
- Depois da rotação de refresh: 13 testes unitários verdes; os 28 ITs ficaram pendentes porque o Docker Desktop apresentou `InternalServerError` no named pipe.
- `docker compose up --build` foi validado na versão Boot 3.5; a revalidação após Boot 4 + RLS está no checklist manual.

## Versões verificadas em 28/11/2026

| Componente | Versão | Observação |
|---|---|---|
| Java | 21 (Temurin) | requisito do projeto |
| Maven | 3.9.9 | wrapper gerado com a mesma versão |
| Spring Boot | 4.2.0 | release estável de 19/11/2026; suporte OSS até 31/12/2027 |
| Spring Framework | 7.1.0 | gerenciado pelo Boot 4.2.0 |
| Spring Security | 7.2.0 | gerenciado pelo Boot 4.2.0 |
| Hibernate ORM | 7.4.15.Final | gerenciado pelo Boot 4.2.0 |
| Jackson | 3.1.8 | `tools.jackson` (Jackson 3) |
| Flyway | 12.11.0 | gerenciado pelo Boot 4.2.0 |
| Testcontainers | 2.0.5 | gerenciado pelo Boot 4.2.0 |
| Driver PostgreSQL | 42.7.14 | gerenciado pelo Boot 4.2.0 |
| JUnit | 6.1.3 | gerenciado pelo Boot 4.2.0 |
| springdoc-openapi | 3.2.1 | release compilada sobre Spring Boot 4.2.0 |
| PostgreSQL (imagem) | 17-alpine | versão estável e validada; PG 18 exige nova rodada de testes |

## Por que Spring Boot 4.2.0?

O projeto migrou da última linha 3.x (3.5.16, já em suporte comercial) para a linha 4.2, que é a release estável atual. A migração exigiu Spring Framework 7, Security 7, Hibernate 7, Jackson 3, Testcontainers 2 e starters modulares do Boot 4. As versões exatas estão na tabela acima e foram verificadas no Maven Central.

## Comandos

```bash
./mvnw test           # 13 testes unitários
./mvnw verify         # unitários + 28 ITs + RlsIT (exige Docker)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
docker compose up --build
docker compose down -v
```

No Windows: `mvnw.cmd`.

## Variáveis de ambiente

| Variável | Padrão local | Uso |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/enterprise` | conexão JDBC |
| `DB_APP_USER` | `enterprise_app` | role da aplicação, sem BYPASSRLS |
| `DB_APP_PASSWORD` | `enterprise_app` | senha da role da aplicação (dev) |
| `DB_MIGRATION_USER` | `enterprise` | conta administrativa usada só pelo Flyway |
| `DB_MIGRATION_PASSWORD` | `enterprise` | senha da conta de migração (dev) |
| `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | `enterprise` / `enterprise` / `enterprise` | container PostgreSQL (admin) |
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
- `POST /api/v1/auth/logout`
- `GET /api/v1/auth/me`
- `/api/v1/clientes`
- `/api/v1/produtos`
- `/api/v1/pedidos`
- `GET /api/v1/auditoria/{entidade}/{id}`
- `GET /actuator/health`
- `/swagger-ui.html`

## Decisões pendentes / próximas evoluções

- Revalidar Docker/Compose e todos os ITs após Boot 4, rotação de refresh e RLS.
- Publicar a rodada final e acompanhar o CI remoto.
- Gerar métricas reais de cobertura com JaCoCo e atualizar o README.
- Rotação automatizada da senha da role `enterprise_app` em produção.
- Revogação imediata de access tokens, se o requisito de segurança exigir.
