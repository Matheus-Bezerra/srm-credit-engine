# SRM Credit Engine

Precificação e liquidação de recebíveis (duplicatas e cheques pré-datados) com pagamento em BRL ou USD. O operador simula o valor líquido em tempo real, liquida com segurança contra retry e duplo clique, e consulta um extrato imutável e auditável.

![Demo: simulação e liquidação em USD (golden case C3), pendentes com liquidação individual e em lote, extrato filtrado, cotação manual e versão mobile](docs/assets/demo.gif)

**Stack:** Java 25 + Spring Boot 4.2 (hexagonal), PostgreSQL 18 + Flyway, Resilience4j, Micrometer/Prometheus/Grafana, Next.js 16 + React 19 + TypeScript, Docker Compose, GitHub Actions.

## Como rodar

Requisitos: Docker com Compose.

```bash
cp .env.example .env
docker compose up --build
```

| Serviço | URL |
|---|---|
| Painel do operador | http://localhost:3000 |
| API (Swagger UI) | http://localhost:8080/swagger-ui.html |
| Health / métricas | http://localhost:8080/actuator/health · `/actuator/prometheus` |
| Grafana (dashboard "SRM Credit Engine") | http://localhost:3001 (usuário e senha no `.env`) |
| Prometheus | http://localhost:9090 |

O banco sobe com três cedentes e 30 recebíveis pendentes de demonstração. A cotação BRL/USD vem de um provedor simulado, atualizado a cada 15 min.

<details>
<summary>Simular falha do provedor de câmbio</summary>

```bash
FX_MOCK_FAILURE_RATE=1 docker compose up      # toda chamada ao provedor falha
FX_MOCK_LATENCY=3s docker compose up          # toda chamada estoura o timeout de 2 s
```

A API tenta de novo e, com falhas seguidas, abre o circuito (painel no Grafana). O pagamento em USD **não para na hora**: segue com a última cotação gravada enquanto ela tiver menos de 4 h e, depois disso, responde 503 sem gravar nada. Uma cotação manual (tela Câmbio ou `POST /fx-rates`) destrava. Pagamento em BRL não consulta câmbio e nunca é afetado.
</details>

## Testes

```bash
cd api && ./mvnw verify                 # Checkstyle + testes; precisa do Docker (Testcontainers sobe um Postgres real)
cd frontend && npm ci && npm test       # também: npm run lint · typecheck · format:check
```

A CI (`.github/workflows/ci.yml`) roda os dois e ainda valida o build das imagens do Compose.

O que os testes provam:
- os golden cases C1 a C3 do enunciado batem **ao centavo**, além das bordas do [SPEC §4](SPEC.md#4-critérios-de-aceite);
- concorrência real (threads + Postgres) não liquida o mesmo recebível duas vezes;
- idempotência: repetir o pedido devolve a original, e mudar o pedido com a mesma chave é recusado;
- `settlements` é imutável no próprio banco, por trigger;
- com o câmbio fora do ar, nada é gravado e a resposta é 503.

## API

| Método e rota | O que faz |
|---|---|
| `POST /pricing/simulations` | Simula VP e deságio em BRL ou USD, sem gravar nada |
| `POST /receivables` · `GET /receivables` · `GET /receivables/{id}` | Cadastra e consulta títulos |
| `POST /settlements` | Liquida um título (header `Idempotency-Key` obrigatório) |
| `POST /settlements/batch` | Liquida de 1 a 100 títulos, cada um na sua transação (200 ou 207) |
| `GET /settlements` · `GET /settlements/{id}` | Extrato com filtros (período, cedente, moeda) e paginação no servidor |
| `GET /fx-rates/current` · `POST /fx-rates` | Cotação vigente e cotação manual |
| `GET /assignors` | Cedentes |

Erros saem como ProblemDetail (RFC 9457) com status semântico: 400, 404, 409, 422 ou 503. Valores monetários trafegam como string decimal (`"92859.94"`), e o frontend nunca calcula, só exibe.

<details>
<summary>Swagger UI</summary>

![Swagger UI com as rotas agrupadas por cedentes, liquidações, câmbio, recebíveis e precificação](docs/assets/swagger.png)
</details>

## Decisões principais

- **Dinheiro:** `BigDecimal` com `DECIMAL128` nos cálculos intermediários e `HALF_EVEN` com 2 casas só no resultado final; `NUMERIC` no banco.
- **Prazo:** dias corridos ÷ 30, com expoente fracionário (`exp`/`ln` próprios). Fica isolado em `TermConvention`, então trocar para DU/252 é uma mudança local.
- **Spread por tipo** via Strategy: um tipo novo de recebível é uma strategy nova.
- **Câmbio:** usa a taxa vigente no instante da liquidação, que fica gravada no registro. Taxa com mais de 4 h → 503. A chamada ao provedor tem timeout, retry e circuit breaker, e acontece **fora** da transação.
- **Concorrência:** optimistic lock (`@Version`) + `UNIQUE(receivable_id)` como rede de segurança.
- **Liquidação síncrona, sem broker:** o operador precisa da resposta na hora e o cálculo é local.

Premissas, perguntas ao negócio e critérios de aceite estão em [SPEC.md](SPEC.md). O que foi cortado e por quê está em [DECISIONS.md](DECISIONS.md).

## Estrutura

```
api/        backend Spring Boot (adapter/in → application → domain ← adapter/out)
frontend/   painel do operador (Next.js)
infra/      Prometheus e Grafana provisionados
docs/       C4, diagrama ER e roadmap
```

## Documentação

- [SPEC.md](SPEC.md): fonte da verdade (premissas P1–P14, precisão numérica, aceite)
- [DECISIONS.md](DECISIONS.md): cortes e simplificações
- [REVIEW.md](REVIEW.md): code review do endpoint do Anexo A, por severidade
- [docs/c4.md](docs/c4.md): diagrama C4 (contexto e containers)
- [docs/er.md](docs/er.md): modelo de dados
- [docs/roadmap.md](docs/roadmap.md): etapas e progresso
- [AI_USAGE.md](AI_USAGE.md): como a IA foi usada e onde errou

<details>
<summary>Fluxo de trabalho no Git</summary>

GitHub Flow: uma branch curta por etapa a partir da `main`, PR revisado e merge; nada direto na `main`. Commits seguem Conventional Commits, e o corpo explica o porquê. Git Flow (`develop`/`release`) seria burocracia sem ganho para um time pequeno com entrega contínua.
</details>
