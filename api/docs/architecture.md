# Arquitetura da API

API do SRM Credit Engine: precifica recebíveis, liquida com idempotência e controle de concorrência, mantém a cotação de câmbio USD/BRL e expõe o extrato. É **hexagonal pragmática**, baseada numa skill de arquitetura hexagonal para microsserviços Java e adaptada ao tamanho deste projeto: um serviço, um banco e uma integração externa.

## Princípios

1. **O negócio não conhece tecnologia.** `domain` não importa Spring, JPA, Jackson nem HTTP. Preço e regras de liquidação se testam sem subir banco, e trocar o provedor de câmbio não mexe nelas.
2. **Dinheiro, taxa e câmbio só em `BigDecimal`** (e `NUMERIC` no Postgres). No JSON saem como string decimal. Nunca `float` nem `double`; o Checkstyle falha o build se aparecer um.
3. **Domínio com comportamento.** Os dados (`Money`, `Receivable`, `Settlement`…) são `record` imutáveis, com validação no construtor e sem setters. O cálculo fica em classes `final` (`PricingEngine`, as estratégias por tipo, `SettlementCalendar`). `Receivable.settle()` recusa o que já foi liquidado e devolve um recebível novo, sem alterar o original.
4. **Só existe o que tem responsabilidade real.** Sem `port/in`, MapStruct, eventos, outbox, mensageria, cache nem `domain/service`. Cada corte e seu motivo estão no [DECISIONS.md](../../DECISIONS.md).
5. **Erro nunca volta com `200`.** Todo erro sai como ProblemDetail (RFC 9457), em português e sem stack trace.

## Stack

- Java 25 + Spring Boot 4.2, Maven Wrapper.
- PostgreSQL + Flyway (migrations em `src/main/resources/db/migration`).
- Spring Data JPA nos agregados e `JdbcClient`/SQL nativo no extrato.
- Resilience4j (timeout, retry e circuit breaker do câmbio).
- Micrometer + Prometheus, logs JSON (ECS) com `correlationId`.
- springdoc OpenAPI, Lombok nos adapters e services.
- JUnit + Testcontainers (Postgres real). Checkstyle enxuto no `./mvnw verify`.

## Estrutura de pastas

Base: `dev.matheus.creditengine`.

```text
domain/                    # o negócio, sem framework
├── (raiz)                 # Money, Currency, ExchangeRate, ReceivableType
├── pricing/               # PricingEngine, estratégias por tipo, TermConvention, DecimalMath
├── receivable/            # Receivable
├── settlement/            # Settlement
├── fx/                    # FxQuote
├── assignor/              # Assignor
└── exception/             # erros de regra de negócio

application/
├── service/               # um pacote por assunto: pricing, settlement, receivable, fx, assignor
├── port/out/              # contratos que a aplicação exige do mundo externo
│   ├── persistence/       # *Repository, SettlementStatementQuery
│   └── fx/                # FxRateProvider
└── shared/                # Instants (relógio e fuso)

adapter/
├── in/
│   ├── web/               # api/ (interfaces com o Swagger), controller/, dto/, exception/, filter/, format/ (formato dos decimais no JSON)
│   └── scheduler/         # FxRateRefreshJob
└── out/
    ├── persistence/       # JPA por agregado (assignor, baserate, fx, receivable, settlement) + SettlementStatementJdbcAdapter (SQL nativo)
    └── fx/                # MockFxRateProvider + ResilientFxRateProvider

config/                    # monta os beans: estratégias de preço, provedor de câmbio, relógio, OpenAPI
```

## Regra de dependência

```text
adapter/in  → application → domain
adapter/out → application.port + domain
domain      → nada de fora
```

Dá para conferir com `grep` nos imports: hoje `domain` não importa `application`, `adapter`, `config`, Spring, JPA nem Jackson; `application` não importa `adapter`; `adapter/in` não importa `adapter/out`; e `adapter/out` não importa `application.service`.

**Onde o `application` conhece o framework, de propósito:** `@Service`, `TransactionTemplate` (a transação de liquidação é aberta no código, só em volta das gravações), `MeterRegistry` (métricas de negócio) e `@ConfigurationProperties` em `FxRateSettings`. Esconder isso atrás de interfaces seria abstração sem ganho com um só canal de entrada.

## Como as peças se falam

- **Controller** só traduz: recebe o DTO, chama o service e devolve o DTO de resposta. Os DTOs são separados do domínio, e o mapeamento é manual. O Swagger fica numa interface `*Api`, que o controller implementa.
- **Service** orquestra: lê pelas portas, chama o domínio e grava. Um pacote por assunto.
- **Porta de saída** é uma interface na linguagem do negócio (`ReceivableRepository`, `FxRateProvider`). O adapter a implementa e converte entidade JPA em objeto de domínio com `toDomain()`.
- **Precificação** usa Strategy por tipo de recebível (duplicata, cheque), e a convenção de prazo fica isolada em `TermConvention`.

## Fluxo da liquidação

`POST /settlements` → `SettlementController` → `SettlementService.settle`:

1. **Replay.** A chave de idempotência já existe? Mesmo pedido: devolve a liquidação original (200). Pedido diferente: `422`.
2. **Regra de negócio.** `Receivable.settle()` recusa o recebível já liquidado (`409`) antes de precificar ou chamar o câmbio.
3. **Precificação** (`PricingService`), com a cotação de câmbio se o pagamento for em USD. Fora de transação, para não segurar conexão do banco enquanto espera o provedor.
4. **Transação curta, só de escrita.** Atualiza o status com a versão lida (`@Version`, optimistic lock) e grava a liquidação e a chave, juntas.
5. **Conflito.** Se outra transação gravou primeiro, relê a chave e decide entre replay, `422` e `409`. O `UNIQUE(settlements.receivable_id)` é a rede de segurança.
6. **Métrica.** `settlements_total` sobe **depois** do commit: replay e corrida perdida não contam.

## Câmbio

O `application` só conhece a porta `FxRateProvider`. `ResilientFxRateProvider` envolve qualquer provedor com `Retry(CircuitBreaker(TimeLimiter(chamada)))`, montado em código (não por anotação) para a ordem ficar visível e testável. Toda falha sai como `FxProviderUnavailableException`. Sem cotação válida (até 4 h), o pagamento em USD responde `503` sem gravar nada, e uma cotação manual (`POST /fx-rates`) destrava.

## Erros

A regra de status fica numa tabela só, `ExceptionProblems`, aplicada pelo `ApiExceptionHandler`: `400` entrada inválida, `404` não encontrado, `409` conflito, `422` regra violada, `503` câmbio indisponível, `500` o resto. O lote (`POST /settlements/batch`) responde `207` quando algum item falha.

## Extrato (atalho de camada)

Leitura pura, com filtros e paginação. `SettlementStatementJdbcAdapter` usa SQL nativo com parâmetros nomeados, em `@Transactional(readOnly = true, isolation = REPEATABLE_READ)`, em vez de montar agregados só para mostrar linhas. A porta continua sendo `SettlementStatementQuery`.

## Testes

- **`domain`:** unitário puro, sem Spring. Aqui estão os golden cases C1 a C3 (`GoldenCasesTest`), que batem ao centavo.
- **`application`:** serviços com portas simuladas, para as janelas de corrida da idempotência.
- **`adapter`:** integração contra Postgres real (Testcontainers), com concorrência de threads reais (`SettlementConcurrencyTest`) e a resiliência do câmbio.
- Teste prova regra de negócio ou borda. Configuração (CORS, infra) não tem teste.

## Comandos

```bash
./mvnw verify      # Checkstyle + testes (precisa do Docker para o Testcontainers)
./mvnw validate    # só o Checkstyle
```

No Docker Compose (a partir da raiz), o serviço `api` sobe em http://localhost:8080, com o Swagger em `/swagger-ui.html` e as métricas em `/actuator/prometheus`.
