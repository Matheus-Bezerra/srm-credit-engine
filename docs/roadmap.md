# Roadmap

Roteiro e progresso do projeto. **Uma etapa por vez, uma branch por etapa** (GitHub Flow, ver `CLAUDE.md`). Marque `[x]` no **último commit do próprio PR** da etapa, depois de o código existir e os testes passarem; assim o merge já entrega o roadmap atualizado. Se uma decisão mudar, atualize o `SPEC.md` na mesma tarefa.

## Decisões já tomadas

| Tema | Decisão |
|---|---|
| Backend | Java + Spring Boot nas versões estáveis mais recentes, **confirmadas via context7** antes do `pom.xml` |
| Arquitetura | Hexagonal pragmática (ver `CLAUDE.md`); serviço Java se chama `api` no Compose |
| Frontend | Next.js + React + TypeScript, shadcn/ui, Tailwind, ESLint, react-hook-form + zod (detalhes definidos na etapa 8) |
| Banco | PostgreSQL + Flyway; JPA para escrita e regras, **SQL nativo parametrizado (`JdbcClient`) só no extrato** |
| Prazo | Dias corridos ÷ 30, expoente fracionário (`SPEC.md` P1) |
| Matemática | `exp`/`ln` implementado no projeto com `MathContext.DECIMAL128`; sem biblioteca externa. `pow(int)` exato quando o prazo é inteiro |
| Câmbio | Mock atrás de `FxRateProvider` + endpoint manual; janela de validade de 4 h. O mock publica em janelas de 15 min; uma linha por janela (`ON CONFLICT DO NOTHING`), sem limpeza (ver `DECISIONS.md`) |
| Auditoria | Sem `settled_by` (sem login no escopo; ver `DECISIONS.md`). Cedentes por seed, sem CRUD |
| Observabilidade | Logs JSON, Micrometer/Prometheus, Grafana no Compose |
| Fluxo de liquidação | **Síncrono, sem broker nesta versão.** O enunciado exige resposta imediata (idempotência, ACID, 409/422 ao operador) e o cálculo é local. Evolução para eventos fica só documentada (etapa 10), não implementada |
| Commits | Conventional Commits, corpo explica o porquê, sem coautoria de IA |

## Em aberto

- Nada no momento.

## Etapas

- [x] **1. `docs/spec`**: SPEC.md, CLAUDE.md, GitHub Flow.
- [x] **2. `feat/scaffold`**: projeto Java/Spring, Docker Compose (`postgres`, `api`, Prometheus, Grafana), migration V1 (cedentes, receivables, fx_rates, settlements, idempotência), diagrama ER.
- [x] **3. `feat/pricing-engine`**: `Money`, `TermConvention`, `PricingStrategy` (Duplicata, Cheque), `PricingEngine`. **Testes primeiro**: C1 a C3 e as bordas do SPEC.
- [x] **4. `feat/fx-engine`**: cotações com vigência, `FxRateProvider` (mock + manual), timeout, retry e circuit breaker, validade de 4 h. Simulação (`POST /pricing/simulations`, BRL e USD) com taxa base vigente, ligando o `PricingEngine` como bean.
- [x] **5. `feat/settlement`**: `POST /receivables` e `POST /settlements`, idempotência, optimistic lock, trigger de imutabilidade. Testes: idempotência, concorrência real (threads + Postgres), imutabilidade, queda do câmbio.
- [x] **6. `feat/statement`**: extrato com filtros (período, cedente, moeda) e paginação server-side.
- [x] **7. `feat/observability`**: logs JSON com `correlationId`, métricas de negócio, dashboard do Grafana provisionado.
- [x] **8. `feat/frontend`**: painel do operador com simulação em tempo real e grid paginado.
- [x] **9. `ci/pipeline`**: GitHub Actions (linter, build e testes do backend; lint, tipos, formatação, testes e build do frontend; build das imagens do Compose).
- [x] **10. `docs/final`**: README, `DECISIONS.md`, diagrama C4 (níveis 1 e 2), justificativa do branching.
  - Opcional, só depois de todo o núcleo sênior pronto: ADR curto (1 página) "sem broker agora, e quando evoluir para eventos" (outbox, consumidores particionados por recebível, idempotência por `messageId`, consistência eventual e um gatilho objetivo de volume). Só incluir o que se consegue defender na defesa.

## Documentos transversais

Não esperar o fim: escrever ao longo do caminho.

- [x] `REVIEW.md` (Anexo A por severidade, com impacto e correção). Independe do código.
- [x] `AI_USAGE.md` (iniciado na etapa 2): registrar cada erro da IA **na hora**, com como foi detectado. Nunca fabricar no fim.
- [x] `DECISIONS.md` (iniciado na etapa 2): anotar cada corte ou simplificação quando ela acontecer.
- [ ] Opcional: post-mortem curto do Anexo B (o tema cai na defesa sênior).
