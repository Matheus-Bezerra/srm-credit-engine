# Diagrama ER

Esquema criado por `api/src/main/resources/db/migration/V1__create_schema.sql`; a `V3__settlement_immutability.sql` acrescenta os triggers de imutabilidade e um índice parcial. Tipos e precisões seguem o [SPEC §3](../SPEC.md#3-precisão-numérica).

```mermaid
erDiagram
    assignors ||--o{ receivables : "cede"
    assignors ||--o{ settlements : "snapshot"
    receivables ||--o| settlements : "liquidado no máximo uma vez"
    fx_rates |o--o{ settlements : "cotação usada (só USD)"
    settlements ||--o| idempotency_keys : "chave da requisição"

    assignors {
        uuid id PK
        char14 cnpj UK
        varchar name
        timestamptz created_at
    }
    base_rates {
        uuid id PK
        numeric_12_8 rate
        timestamptz valid_from UK
        timestamptz created_at
    }
    fx_rates {
        uuid id PK
        currency base_currency "USD"
        currency quote_currency "BRL"
        numeric_18_8 rate "BRL por 1 USD"
        timestamptz valid_from "UK com o par"
        fx_rate_source source "MOCK | MANUAL"
        timestamptz created_at
    }
    receivables {
        uuid id PK
        uuid assignor_id FK
        receivable_type type "DUPLICATA_MERCANTIL | CHEQUE_PRE_DATADO"
        numeric_19_2 face_value "BRL, > 0"
        date due_date
        receivable_status status "PENDING | SETTLED"
        bigint version "optimistic lock"
        timestamptz created_at
        timestamptz updated_at
    }
    settlements {
        uuid id PK
        uuid receivable_id "FK, UK"
        uuid assignor_id FK
        receivable_type receivable_type
        numeric_19_2 face_value
        currency payment_currency "BRL | USD"
        date settlement_date
        int term_days "> 0"
        numeric_12_8 base_rate
        numeric_12_8 spread
        numeric_19_2 present_value_brl
        numeric_19_2 discount_brl "face - VP"
        numeric_19_2 paid_amount "na moeda de pagamento"
        uuid fx_rate_id "FK, nulo em BRL"
        numeric_18_8 fx_rate "nulo em BRL"
        timestamptz fx_rate_valid_from "nulo em BRL"
        timestamptz settled_at
    }
    idempotency_keys {
        varchar idempotency_key PK
        char64 request_hash "SHA-256 de recebível + moeda"
        uuid settlement_id "FK, UK"
        timestamptz created_at
    }
```

## Por que o esquema é assim

- **`settlements` guarda uma cópia (snapshot) do cálculo.** Tipo, face, taxa base, spread, prazo e câmbio são gravados na liquidação, mesmo existindo no recebível ou nas tabelas de taxa. O registro é imutável e precisa se bastar na auditoria: se a taxa base mudar amanhã, a liquidação de hoje continua explicando o próprio valor. O extrato também filtra por cedente e moeda sem join.
- **`UNIQUE (settlements.receivable_id)`** é a última barreira contra liquidação dupla. Ela vale até para quem contornar o optimistic lock (`receivables.version`), por exemplo um script direto no banco.
- **CHECK `ck_settlements_fx_matches_currency`**: em BRL os campos de câmbio são nulos; em USD os três são obrigatórios. A regra de auditoria P6 fica garantida pelo banco, não só pelo código.
- **CHECK `discount_brl = face_value - present_value_brl`**: o deságio é derivado e nunca pode divergir dos valores gravados.
- **Enums nativos do Postgres** (`currency`, `receivable_type`, `receivable_status`, `fx_rate_source`): a lista de valores é definida uma vez, e o banco recusa qualquer valor fora dela, inclusive em `fx_rates.base_currency`/`quote_currency`. A cotação é sempre "reais por 1 dólar" (USD→BRL), e `base <> quote` fica como CHECK. Trade-offs em `DECISIONS.md`.
- **`base_rates` e `fx_rates` têm vigência (`valid_from`).** Vale a linha de maior `valid_from` ≤ instante da liquidação. `fx_rates` é o histórico do que a fonte entregou; a `UNIQUE (base, quote, valid_from)` impede gravar a mesma publicação duas vezes.
- **`idempotency_keys` fica em tabela própria** porque a chave é um conceito do protocolo HTTP, não do domínio de liquidação. Ela é gravada na mesma transação da liquidação (SPEC P10).
- **Índices do extrato:** `settled_at`, `(assignor_id, settled_at)` e `(payment_currency, settled_at)` cobrem os três filtros com ordenação por data.
- **Índice parcial `ix_receivables_pending_created_at`** (`created_at DESC` onde `status = 'PENDING'`): a lista de títulos pendentes do painel. Parcial porque os liquidados, que são a maioria com o tempo, não entram no índice.
- **Imutabilidade (V3):** triggers rejeitam UPDATE, DELETE e TRUNCATE em `settlements` e em `idempotency_keys`; apagar a chave permitiria liquidar de novo com a mesma requisição. O TRUNCATE tem trigger próprio porque não dispara o de linha. O dono do esquema ou um superusuário ainda consegue desligar triggers; o limite e a defesa estão no `DECISIONS.md`.
- **A origem do câmbio** (MOCK ou MANUAL) não é copiada para `settlements`: a leitura busca em `fx_rates` por `fx_rate_id`, porque a cotação gravada nunca muda.
