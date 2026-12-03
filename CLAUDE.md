# CLAUDE.md

Orientações para qualquer agente (ou pessoa) que trabalhe neste repositório. Leia antes de qualquer tarefa.

## O que é

**SRM Credit Engine**: precificação e liquidação de recebíveis (duplicatas, cheques) com caixa multimoedas (BRL/USD). Desafio técnico com alvo **Sênior**: o eixo avaliado é *operação* (concorrência, observabilidade, resiliência, CI, C4) sobre uma base sólida de corretude e robustez.

## Leia primeiro

1. [SPEC.md](SPEC.md): premissas, precisão numérica e critérios de aceite. **Fonte da verdade.** Se o código divergir, a spec manda; se uma decisão mudar, atualize a spec na mesma tarefa e avise.
2. [Enunciado do desafio](docs/desafio-tecnico-srm-credit-engine-v2.md): rubrica (seção 11) e anti-padrões (seção 12).
3. [docs/roadmap.md](docs/roadmap.md): decisões tomadas, etapas e progresso. **Comece por aqui para saber qual é a próxima etapa.**
4. `DECISIONS.md`: o que foi cortado e por quê.
5. [api/docs/architecture.md](api/docs/architecture.md) e [frontend/docs/architecture.md](frontend/docs/architecture.md): a arquitetura de cada parte, como ela está no código.

## Git (regras fixas)

- **Só faça `git commit`, `git push` ou merge de PR quando o usuário pedir explicitamente, e só o que ele pediu.** Pedido numa etapa não vale para as seguintes.
- **Sem coautoria de IA:** não adicione `Co-Authored-By` nem rodapé "Generated with Claude Code" em commits ou PRs. O histórico mostra só a autoria do usuário.
- **Estratégia: GitHub Flow, uma branch por vez.**
  1. Criar a branch a partir da `main` atualizada.
  2. Commits da etapa (com aprovação do usuário).
  3. O usuário faz push, abre o PR, faz merge e apaga a branch.
  4. Só então criar a próxima branch. **Nunca duas branches de trabalho abertas ao mesmo tempo**, nem branch criada a partir de outra branch.
  - Por quê: time pequeno e entrega contínua; Git Flow (`develop`/`release`) seria burocracia sem ganho, e branches paralelas gerariam dependências e conflitos.
- Nada direto na `main`. Nomes: `feat/...`, `fix/...`, `docs/...`, `test/...`, `chore/...`, `ci/...`.
- `CONTEXTO.md` é nota local e **não é versionado** (está no `.gitignore`).
- **Conventional Commits** em blocos atômicos (um commit = uma ideia que compila e passa nos testes).
- **Revisão commit a commit.** Implemente um passo do plano por vez e pare: mostre o que mudou, o resultado dos testes e a mensagem de commit sugerida, e só commite quando o usuário disser "pode commitar". Não encadeie passos sozinho. Por quê: cada revisão fica pequena e o histórico conta a etapa. Só o pedido explícito de commit autoriza; uma frase sobre outro assunto, não.
- Assunto curto no imperativo (`feat(pricing): ...`); **o corpo explica o porquê**: o problema, a decisão e o trade-off. Não liste arquivos nem repita o diff.
- Escopos: `pricing`, `fx`, `settlement`, `statement`, `api`, `persistence`, `observability`, `frontend`, `infra`, `ci`, `docs`.
- Descrições de PR escritas para ensinar: contexto → decisão → alternativas descartadas → como verificar. Um dev júnior deve aprender lendo.

Exemplo:

```
feat(settlement): rejeitar liquidação concorrente com optimistic lock

Duas requisições simultâneas para o mesmo recebível passavam pela
checagem de status antes de qualquer uma gravar. O @Version no
recebível faz a segunda transação falhar no commit, e o UNIQUE em
settlements.receivable_id cobre quem contornar a entidade.
Preferimos optimistic a SELECT FOR UPDATE porque conflito é raro
e não queremos segurar lock durante a chamada de câmbio.
```

## Anti-padrões (eliminatórios ou contam contra)

- `float`/`double` para dinheiro, taxa ou câmbio. Só `BigDecimal` (Java), `NUMERIC` (Postgres) e string decimal no JSON. O frontend nunca calcula valores, só exibe o que a API devolve.
- Exceção engolida, `catch` vazio, erro respondido com `200 OK`. Erros saem como ProblemDetail (RFC 9457) com status semântico.
- SQL concatenado. Sempre parâmetros.
- Volume sem critério: pacotes/classes/interfaces sem uso, camadas vazias, testes de happy path em massa. Cada teste prova uma regra ou borda.

## Stack

- Backend: Java + Spring Boot (linhas estáveis mais recentes), Maven Wrapper, PostgreSQL, Flyway, Resilience4j, Micrometer/Prometheus, springdoc OpenAPI, Testcontainers, Lombok.
- Frontend: Next.js + React + TypeScript, shadcn/ui, Tailwind, ESLint, react-hook-form + zod.
- Infra: Docker Compose (`postgres`, `api` (backend Java), `frontend`, `prometheus`, `grafana`), GitHub Actions.
- **Versões:** consulte a documentação atual via context7 antes de adicionar ou atualizar qualquer dependência. Não invente versões. Se houver incompatibilidade, avise e peça aprovação antes de rebaixar.

## Arquitetura

Hexagonal pragmática. O mapa de pacotes, o que foi cortado em relação à skill de arquitetura hexagonal em que ela se baseia e o fluxo da liquidação estão em [api/docs/architecture.md](api/docs/architecture.md); as regras do frontend, em [frontend/CLAUDE.md](frontend/CLAUDE.md). Em conflito, vale este arquivo.

- `adapter/in → application → domain`; `adapter/out → application.port + domain`; `domain` não importa Spring, JPA nem HTTP.
- Sem `port/in`, sem MapStruct (mapper manual), sem pacote `usecase`. Services em `application/service`.
- Domínio com comportamento, imutável (`record` com validação no construtor, sem Lombok e sem setters). Entidades JPA separadas.
- Precificação via **Strategy** por tipo de recebível; convenção de prazo isolada (`TermConvention`).
- Relatórios (extrato) podem atalhar para duas camadas com SQL nativo/`JdbcClient`.
- Crie um pacote só quando houver uma responsabilidade real.

## Idioma

- Código em inglês (classes, campos, rotas, tabelas).
- Português em docs, mensagens de erro e validação, textos do Swagger e mensagens de log.
- Horários guardados em `timestamptz` (o Postgres normaliza para UTC) e recebidos e devolvidos na API como data-hora de Brasília (`America/Sao_Paulo`), ISO-8601 **sem offset** (`2026-11-30T22:23:07`). Logs seguem em UTC.

## Como trabalhar

- Teste primeiro nas regras de negócio: os golden cases C1–C3 precisam bater **ao centavo**.
- Rode build e testes antes de dizer que terminou e informe o que passou e o que falhou.
- Teste de concorrência precisa de concorrência real (threads + Postgres via Testcontainers), não duas chamadas sequenciais.
- Não versione segredos; use `.env.example`.
- **AI_USAGE.md:** quando a IA errar (alucinação, código inseguro ou sutilmente incorreto), registre na hora o erro, como foi detectado (teste, review, golden case) e a correção. Nunca fabrique esse registro.
