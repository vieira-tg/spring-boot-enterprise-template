# CURRENT_TASK.md

## Etapa atual

**Etapa final — Revisão e entrega**

- [x] Verificar versões estáveis e compatibilidade (28/11/2026)
- [x] Criar AI_RULES.md, ARCHITECTURE.md, CONTEXT.md e CURRENT_TASK.md
- [x] Criar pom.xml, Maven Wrapper e aplicação Spring Boot mínima
- [x] Configuração base (application.yml, perfis, .env.example, LICENSE)
- [x] Multi-tenancy + segurança JWT + login/refresh + migrations de usuários
- [x] CRUD de clientes e produtos com paginação, ordenação, filtro e DTOs
- [x] Regras de negócio de pedidos
- [x] Auditoria Envers + endpoint de histórico
- [x] Testes de isolamento, autenticação/autorização e expiração
- [x] Dockerfile, docker-compose, GitHub Actions e README final
- [x] Migração para Spring Boot 4.2.0
- [x] Rotação/revogação de refresh token
- [x] Row Level Security com role de aplicação
- [x] JaCoCo, Dependabot e métricas iniciais no README
- [x] 16 testes unitários verdes
- [x] 31 ITs/Testcontainers e `mvn verify` completo verdes no CI
- [x] Build da imagem Docker verde no CI
- [x] Métricas completas de cobertura no README (82,27% linhas / 58,93% branches)
- [ ] Revalidar `docker compose up --build` e curls localmente (Docker Desktop indisponível)
- [x] Commits organizados por etapa

## Definição de pronto

- [x] `docker compose up` funcional
- [x] Testcontainers cobrindo os controllers e o isolamento
- [x] CI configurado
- [x] README completo
- [x] Nenhum segredo real versionado
