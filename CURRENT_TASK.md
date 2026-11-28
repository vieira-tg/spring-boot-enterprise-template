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
- [x] Revisão geral e `mvn verify` final (34 testes verdes)
- [x] `docker compose up` validado com healthchecks
- [x] Commits organizados por etapa

## Definição de pronto

- [x] `docker compose up` funcional
- [x] Testcontainers cobrindo os controllers e o isolamento
- [x] CI configurado
- [x] README completo
- [x] Nenhum segredo real versionado
