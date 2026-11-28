# Pendências de testes manuais

Checklist vivo daquilo que **não será validado automaticamente nesta rodada** e deve ser conferido manualmente antes de considerar a próxima entrega fechada.

> Regra desta rodada: implementação e testes unitários são obrigatórios; **Docker, Compose, imagem, CI remoto e Swagger em runtime ficam pendentes de teste manual**. Nenhum item abaixo deve ser marcado como concluído sem execução real.
>
> **Estado desta rodada:** 16 testes unitários e **31 ITs** verdes no CI, que também construiu a imagem Docker. A V6/RLS foi aplicada contra PostgreSQL 17 real nos Testcontainers. O Docker Desktop **local** segue com `500 InternalServerError`, portanto os itens de execução manual/local abaixo continuam pendentes. O CI não substitui a inspeção visual de Swagger, curls, Compose e políticas no banco.

## Ambiente de referência

- Windows, PowerShell.
- Docker Desktop (para Compose/Testcontainers manual).
- Java 21 e Maven Wrapper.
- Repositório: `H:\GithubProjetosPublicos\spring-boot-enterprise-template`.

## 1. Migração Spring Boot 4.x

| ID | Teste | Comando / verificação | Resultado esperado | Status |
|---|---|---|---|---|
| B4-01 | Build e testes após a migração | `.\mvnw.cmd -B clean verify` | 47 testes verdes no CI (16 unit + 31 IT) | **Concluído (CI)** |
| B4-02 | Subida da aplicação com PostgreSQL local | `docker compose up -d postgres` + `.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev` com as variáveis do `.env` | Aplicação sobe, Flyway aplica migrations e login funciona | Pendente |
| B4-03 | Health e Info | `curl http://localhost:8080/actuator/health` | `{"status":"UP"}` | Pendente |
| B4-04 | OpenAPI e Swagger | `curl http://localhost:8080/v3/api-docs` e abrir `/swagger-ui.html` | JSON 200 e UI carregando | Pendente |
| B4-05 | Serialização de datas no Jackson 3 | Criar cliente e conferir `criadoEm` | Data ISO-8601, não timestamp numérico | Pendente |
| B4-06 | Dockerfile multi-stage | `docker build -t spring-boot-enterprise-template:boot4 .` | Build conclui | **Concluído (CI)** |
| B4-07 | Imagem em execução | Subir a imagem com PostgreSQL e aguardar healthcheck | Container `healthy`, usuário não-root | Pendente |
| B4-08 | Camadas do jar | Inspecionar `/app` no container | `app.jar` + `lib/` conforme layout do Boot 4 | Pendente |
| B4-09 | Tamanho da imagem | `docker images` | Registrar o tamanho real no README, se for métrica adotada | Pendente |

## 2. Rotação e revogação de refresh token

| ID | Teste | Comando / verificação | Resultado esperado | Status |
|---|---|---|---|---|
| RT-01 | Login cria refresh token persistido | Login e consulta em `refresh_tokens` | Uma linha ativa, com `jti`, `familia_id`, `expira_em` | Pendente |
| RT-02 | Refresh rotaciona | `POST /auth/refresh` com token válido | Novo par; token antigo com `revogado_em` e `substituido_por` preenchidos | Pendente |
| RT-03 | Reuso do refresh antigo | Repetir `POST /auth/refresh` com o token antigo | HTTP 401 e revogação de todos os tokens ativos da família | Pendente |
| RT-04 | Token novo após detecção de reuso | Usar o token emitido em RT-02 | HTTP 401, pois a família foi revogada | Pendente |
| RT-05 | Logout | `POST /auth/logout` com refresh token | HTTP 204 e token revogado | Pendente |
| RT-06 | Refresh após logout | Reutilizar o token do logout | HTTP 401 | Pendente |
| RT-07 | Access token continua válido | Chamar `/auth/me` com access token após logout | HTTP 200 até expirar (limitação documentada) | Pendente |
| RT-08 | Refresh token como access | Usar refresh em `/api/v1/clientes` | HTTP 401 | Pendente |
| RT-09 | Expiração do refresh | Aguardar/forçar expiração de um token | HTTP 401 e token marcado como expirado/revogado | Pendente |
| RT-10 | Concorrência | Duas chamadas simultâneas com o mesmo refresh | Apenas uma rotação bem-sucedida; a outra deve falhar sem corromper a família | Pendente |

## 3. Row Level Security no PostgreSQL

| ID | Teste | Comando / verificação | Resultado esperado | Status |
|---|---|---|---|---|
| RLS-01 | Role de aplicação separada | Consultar `pg_roles` | `enterprise_app` existe e **não** é superuser | Pendente |
| RLS-02 | Flyway com usuário administrativo | Subir banco vazio via Compose | Migrations V1–V6 aplicadas pelo usuário admin | Pendente |
| RLS-03 | Aplicação com usuário restrito | Conectar a app como `enterprise_app` | Login e CRUD funcionam com grants mínimos | Pendente |
| RLS-04 | Políticas habilitadas e forçadas | `select relrowsecurity, relforcerowsecurity from pg_class where relname in (...)` | `true` para tabelas de negócio, `_aud` e `revisoes` | Pendente |
| RLS-05 | Variável de sessão | Inspecionar `current_setting('app.tenant_id', true)` durante uma requisição | Contém o tenant do JWT | Pendente |
| RLS-06 | Leitura cruzada no banco | Com contexto `tenant-beta`, `select count(*) from clientes where tenant_id='tenant-alfa'` | `0` | Pendente |
| RLS-07 | Escrita cruzada no banco | Com contexto `tenant-beta`, inserir cliente `tenant-alfa` via SQL | Erro de row-level security | Pendente |
| RLS-08 | Login fora de tenant | Autenticar sem `app.tenant_id` | Login funciona; tabelas de negócio não vazam | Pendente |
| RLS-09 | Auditoria sob RLS | Criar/alterar/excluir e consultar histórico | Revisões do tenant correto, sem erro de policy | Pendente |
| RLS-10 | Pool de conexões | Duas requisições seguidas de tenants diferentes | Nenhum vazamento de `app.tenant_id` entre conexões | Pendente |
| RLS-11 | Volume existente | Subir com volume criado antes da V6 | Migration cria role/grants e a aplicação reinicia | Pendente |
| RLS-12 | Superuser bypass | Documentar/confirmar que admin Flyway ignora RLS | Admin pode aplicar seed; app não pode ler outro tenant | Pendente |

## 4. Métricas, JaCoCo e Dependabot

| ID | Teste | Comando / verificação | Resultado esperado | Status |
|---|---|---|---|---|
| MT-01 | Relatório JaCoCo | `.\mvnw.cmd verify` e abrir `target/site/jacoco/index.html` | Relatório gerado | **Concluído (CI)** |
| MT-02 | Números do README | Comparar linha/ramo do README com `jacoco.csv` | 82,27% linhas / 58,93% branches | **Concluído (CI)** |
| MT-03 | Artefato no CI | Ver artefato `jacoco-report` no run do Actions | Download disponível | **Concluído (CI)** |
| MT-04 | Dependabot Maven | Abrir a aba Dependabot no GitHub | Ecossistema Maven reconhecido | **Concluído (CI)** |
| MT-05 | Dependabot Actions/Docker | Conferir configuração após push | Ecossistemas listados | **Concluído (CI)** |
| MT-06 | Badge/CI | Abrir README no GitHub | Badge do CI verde e links corretos | **Concluído (CI)** |

## 5. CI remoto e publicação

| ID | Teste | Comando / verificação | Resultado esperado | Status |
|---|---|---|---|---|
| CI-01 | Push da branch | `git push origin main` | Commit publicado | **Concluído** |
| CI-02 | Job de testes | GitHub Actions | `Build e testes` verde | **Concluído (CI)** |
| CI-03 | Job da imagem | GitHub Actions | `Build da imagem Docker` verde | **Concluído (CI)** |
| CI-04 | Badge | README no GitHub | Badge refletindo o último run | **Concluído (CI)** |
| CI-05 | Metadados do repositório | Página do GitHub | Descrição e topics corretos | **Concluído** (descrição + 12 topics) |

## 6. Segurança e comportamento funcional

| ID | Teste | Comando / verificação | Resultado esperado | Status |
|---|---|---|---|---|
| SEC-01 | Sem token | `GET /api/v1/clientes` | 401 `application/problem+json` | Pendente |
| SEC-02 | Perfil errado | `USUARIO` tentando `POST /api/v1/clientes` | 403 `application/problem+json` | Pendente |
| SEC-03 | Token expirado | Token com `exp` no passado | 401 | Pendente |
| SEC-04 | Refresh como access | Bearer com refresh token | 401 | Pendente |
| SEC-05 | Isolamento via API | Tenant A tentando ler/alterar id do tenant B | 404 e listas vazias | Pendente |
| SEC-06 | Histórico de auditoria | `GET /api/v1/auditoria/clientes/{id}` | Usuário e tenant corretos; outro tenant vê lista vazia | Pendente |
| SEC-07 | Segredo de desenvolvimento | Subir sem `.env` | Compose usa segredo dev documentado e app sobe | Pendente |
| SEC-08 | Segredo real | Subir com `JWT_SECRET` forte no `.env` | Tokens emitidos/validados com a chave nova | Pendente |
| SEC-09 | Erros RFC 7807 | Provocar 400, 401, 403, 404, 409 e 422 | Todos em `ProblemDetail` | Pendente |

## 7. README, curls e documentação

| ID | Teste | Comando / verificação | Resultado esperado | Status |
|---|---|---|---|---|
| DOC-01 | Curls do README | Executar login, criar cliente, produto, pedido, listar e auditar | Respostas compatíveis com os exemplos | Pendente |
| DOC-02 | IDs de exemplo | Comparar `clienteId`, `produtoId` e `pedidoId` | Exemplos não induzem a erro em banco limpo | Pendente |
| DOC-03 | Seção de segredos | Ler README e `.env.example` | Fica claro que o valor padrão é só desenvolvimento | Pendente |
| DOC-04 | Seção RLS | Ler documentação de RLS | Explica variável de sessão, policies, role e limitações | Pendente |
| DOC-05 | Seção de métricas | Conferir data/commit dos percentuais | Métricas identificadas por commit/data | Pendente |
| DOC-06 | Links internos | Clicar em ARCHITECTURE, AI_RULES, RLS, LICENSE | Sem links quebrados | Pendente |

## Ordem sugerida de execução manual

1. `mvn verify` local.
2. Subir PostgreSQL + aplicação com `dev`.
3. Executar curls de autenticação, CRUD, pedido e auditoria.
4. Testar rotação/revogação de refresh.
5. Validar RLS pelo banco e pela API.
6. Gerar/validar JaCoCo.
7. Build e execução Docker/Compose com volume novo e com volume existente.
8. Push e acompanhar CI.
9. Revisar README com números reais.

## Observações

- Itens marcados como **Concluído** só podem receber essa marca após evidência real (comando, resposta ou link do run).
- O teste manual de Docker foi deliberadamente adiado nesta rodada.
- Se um item falhar, registrar o erro exato e abrir correção antes de marcar os itens dependentes.
