-- Esquema inicial. Tipos numéricos seguem o SPEC §3: valores NUMERIC(19,2), taxas NUMERIC(12,8),
-- câmbio NUMERIC(18,8). Horários sempre TIMESTAMPTZ: o Postgres guarda o instante normalizado, e a API o devolve
-- no fuso de Brasília (America/Sao_Paulo, ver DECISIONS.md).

-- Tipos enumerados nativos. Para acrescentar um valor: ALTER TYPE ... ADD VALUE (o valor novo só pode ser
-- usado depois do commit da migration). Remover ou renomear exige recriar o tipo (ver DECISIONS.md).
CREATE TYPE currency AS ENUM ('BRL', 'USD');
CREATE TYPE receivable_type AS ENUM ('DUPLICATA_MERCANTIL', 'CHEQUE_PRE_DATADO');
CREATE TYPE receivable_status AS ENUM ('PENDING', 'SETTLED');
CREATE TYPE fx_rate_source AS ENUM ('MOCK', 'MANUAL');

-- Cedentes: empresas que vendem o recebível ao fundo. Cadastrados por seed (sem CRUD, ver DECISIONS.md).
CREATE TABLE assignors (
    id          UUID          PRIMARY KEY,
    cnpj        CHAR(14)      NOT NULL,
    name        VARCHAR(200)  NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uk_assignors_cnpj UNIQUE (cnpj),
    CONSTRAINT ck_assignors_cnpj_digits CHECK (cnpj ~ '^[0-9]{14}$')
);

-- Taxa base mensal com vigência (SPEC P2). Vale a de maior valid_from <= instante da liquidação.
CREATE TABLE base_rates (
    id          UUID           PRIMARY KEY,
    rate        NUMERIC(12,8)  NOT NULL,
    valid_from  TIMESTAMPTZ    NOT NULL,
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uk_base_rates_valid_from UNIQUE (valid_from),
    CONSTRAINT ck_base_rates_rate CHECK (rate > 0)
);

-- Histórico das cotações entregues pela fonte (mock ou manual), SPEC P6-P8.
-- rate = quantas unidades de quote_currency valem 1 base_currency (USD->BRL: reais por dólar).
-- A UNIQUE impede a mesma publicação duas vezes (gravação com ON CONFLICT DO NOTHING).
CREATE TABLE fx_rates (
    id              UUID           PRIMARY KEY,
    base_currency   currency       NOT NULL,
    quote_currency  currency       NOT NULL,
    rate            NUMERIC(18,8)  NOT NULL,
    valid_from      TIMESTAMPTZ    NOT NULL,
    source          fx_rate_source NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uk_fx_rates_pair_valid_from UNIQUE (base_currency, quote_currency, valid_from),
    CONSTRAINT ck_fx_rates_rate CHECK (rate > 0),
    CONSTRAINT ck_fx_rates_pair CHECK (base_currency <> quote_currency)
);

-- "Cotação vigente" = maior valid_from <= agora para o par.
CREATE INDEX ix_fx_rates_pair_valid_from ON fx_rates (base_currency, quote_currency, valid_from DESC);

-- Títulos cadastrados (SPEC P9). Face sempre em BRL (P13). version = optimistic lock (P11).
CREATE TABLE receivables (
    id           UUID           PRIMARY KEY,
    assignor_id  UUID           NOT NULL REFERENCES assignors (id),
    type         receivable_type    NOT NULL,
    face_value   NUMERIC(19,2)  NOT NULL,
    due_date     DATE           NOT NULL,
    status       receivable_status  NOT NULL,
    version      BIGINT         NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_receivables_face_value CHECK (face_value > 0)
);

CREATE INDEX ix_receivables_assignor ON receivables (assignor_id);

-- Registro auditável da liquidação. Guarda uma cópia (snapshot) de tudo que entrou no cálculo,
-- para se bastar na auditoria e para o extrato filtrar sem join. Só recebe INSERT (trigger na etapa 5).
CREATE TABLE settlements (
    id                  UUID           PRIMARY KEY,
    receivable_id       UUID           NOT NULL REFERENCES receivables (id),
    assignor_id         UUID           NOT NULL REFERENCES assignors (id),
    receivable_type     receivable_type NOT NULL,
    face_value          NUMERIC(19,2)  NOT NULL,
    payment_currency    currency       NOT NULL,
    settlement_date     DATE           NOT NULL,
    term_days           INTEGER        NOT NULL,
    base_rate           NUMERIC(12,8)  NOT NULL,
    spread              NUMERIC(12,8)  NOT NULL,
    present_value_brl   NUMERIC(19,2)  NOT NULL,
    discount_brl        NUMERIC(19,2)  NOT NULL,
    paid_amount         NUMERIC(19,2)  NOT NULL,
    fx_rate_id          UUID           REFERENCES fx_rates (id),
    fx_rate             NUMERIC(18,8),
    fx_rate_valid_from  TIMESTAMPTZ,
    settled_at          TIMESTAMPTZ    NOT NULL DEFAULT now(),
    -- Rede de segurança contra liquidação dupla, mesmo para quem contornar o optimistic lock.
    CONSTRAINT uk_settlements_receivable UNIQUE (receivable_id),
    CONSTRAINT ck_settlements_term_days CHECK (term_days > 0),
    CONSTRAINT ck_settlements_amounts CHECK (face_value > 0 AND present_value_brl > 0 AND paid_amount > 0
                                             AND discount_brl = face_value - present_value_brl),
    -- Auditoria do câmbio (P6): em BRL não há câmbio; em USD a cotação usada é obrigatória.
    CONSTRAINT ck_settlements_fx_matches_currency CHECK (
        (payment_currency = 'BRL' AND fx_rate_id IS NULL AND fx_rate IS NULL AND fx_rate_valid_from IS NULL)
        OR
        (payment_currency = 'USD' AND fx_rate_id IS NOT NULL AND fx_rate IS NOT NULL AND fx_rate_valid_from IS NOT NULL)
    )
);

-- Índices do extrato (filtros por período, cedente e moeda; SPEC: p95 < 200 ms com 100 mil linhas).
CREATE INDEX ix_settlements_settled_at ON settlements (settled_at);
CREATE INDEX ix_settlements_assignor_settled_at ON settlements (assignor_id, settled_at);
CREATE INDEX ix_settlements_currency_settled_at ON settlements (payment_currency, settled_at);

-- Idempotência (SPEC P10): chave + hash do payload, gravados na mesma transação da liquidação.
CREATE TABLE idempotency_keys (
    idempotency_key  VARCHAR(255)  PRIMARY KEY,
    request_hash     CHAR(64)      NOT NULL,
    settlement_id    UUID          NOT NULL REFERENCES settlements (id),
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uk_idempotency_keys_settlement UNIQUE (settlement_id)
);
