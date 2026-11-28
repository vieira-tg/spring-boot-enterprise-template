# AI_RULES.md

Regras obrigatórias para qualquer pessoa (ou agente de IA) que evoluir este repositório.

## Regras fixas

1. **Sempre `FetchType.LAZY`.** Toda associação JPA (`@OneToMany`, `@ManyToOne`, `@OneToOne`, `@ManyToMany`, `@ElementCollection`) declara `fetch = FetchType.LAZY` de forma explícita, mesmo quando for o padrão da anotação.
2. **Nunca serializar entidade JPA em controller.** A camada HTTP recebe e devolve apenas DTOs em `record`. Entidades só circulam entre `repository`, `service` e `mapper`.
3. **O `tenantId` nunca vem de parâmetro, header ou body.** Ele é obtido exclusivamente do claim `tenant` do JWT de acesso, resolvido no `TenantContext`. Nenhum endpoint aceita `tenantId` como entrada.
4. **Lógica de negócio com `for` explícito e comentário inline em cada passo.** Não usar `stream()` para implementar regra de negócio. Cada iteração e cada decisão relevante tem um comentário em português explicando o porquê.
5. **Nenhum segredo no código.** Credenciais, chaves e URLs sensíveis vêm de variáveis de ambiente. O arquivo `.env.example` documenta as variáveis com valores fictícios de desenvolvimento.
6. **Domínio 100% fictício.** Nomes, e-mails, documentos, empresas e produtos são genéricos. Não incluir dados de empresa ou cliente real.
7. **Idioma.** Código, comentários, Javadoc, logs de negócio, commits e documentação em português do Brasil. Identificadores de código seguem o padrão da linguagem (inglês quando fizer parte do framework).
8. **Testes sem H2.** Integração usa Testcontainers com PostgreSQL real.
9. **Build e testes ao fim de cada etapa.** Nenhuma etapa é considerada concluída com `mvn verify` quebrado.
10. **Commits pequenos e semânticos**, no padrão `feat:`, `fix:`, `docs:`, `test:`, `ci:` ou `chore:`, em português.

## Disciplina de camadas

- `controller`: valida entrada, extrai paginação/filtro, delega ao service e devolve DTO + status HTTP. Não contém regra de negócio.
- `service`: transações, regras de negócio, isolamento por tenant quando necessário e orquestração.
- `repository`: acesso a dados. Consultas não recebem `tenantId` como parâmetro; o Hibernate aplica o discriminador.
- `dto`: `record` de entrada e saída, com Bean Validation nos requests.
- `mapper`: mapeamento manual entre entidade e DTO, sem MapStruct.
- `config`: configuração de infraestrutura (segurança, OpenAPI, JPA).
- `tenant`, `seguranca`, `auditoria`: funcionalidades transversais.

## Segurança

- Senhas com BCrypt.
- JWT de acesso curto e JWT de refresh marcado com o claim `tipo`.
- Token de refresh não pode acessar a API.
- Autorização por perfil com `@PreAuthorize`; perfis disponíveis: `ADMIN` e `USUARIO`.
- Respostas de erro de autenticação/autorização em `ProblemDetail`, sem revelar detalhes internos.
- `tenantId` de negócio sempre validado de forma implícita pelo `@TenantId` do Hibernate e, em consultas de auditoria, de forma explícita.

## Definição de pronto

- `docker compose up` sobe PostgreSQL e aplicação sem passo manual além de copiar `.env.example` quando desejado (há valores padrão de desenvolvimento).
- `./mvnw verify` passa com testes unitários e de integração.
- CI do GitHub Actions fica verde.
- README completo, com diagrama, curl, Swagger, decisões e estrutura.
- Nenhuma entidade JPA exposta em JSON.
