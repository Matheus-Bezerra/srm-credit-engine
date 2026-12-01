-- Imutabilidade da liquidação (SPEC P12): "alterar uma liquidação registrada não é uma operação do sistema" vale
-- também para quem acessa o banco direto. Correção é um novo lançamento (estorno), nunca UPDATE.
-- A chave de idempotência segue a mesma regra: apagá-la permitiria liquidar de novo com a mesma requisição.
--
-- Limite consciente: um superusuário pode desligar triggers (session_replication_role = replica). Contra ele, a
-- defesa é de outra natureza (papel da aplicação sem esse privilégio, log de auditoria do banco, backup).
CREATE FUNCTION reject_append_only_change() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'A tabela % só aceita inclusão: % não é permitido', TG_TABLE_NAME, TG_OP
        USING ERRCODE = 'restrict_violation';
END;
$$;

CREATE TRIGGER trg_settlements_append_only
    BEFORE UPDATE OR DELETE ON settlements
    FOR EACH ROW EXECUTE FUNCTION reject_append_only_change();

-- TRUNCATE não dispara trigger de linha; sem este, apagaria tudo de uma vez.
CREATE TRIGGER trg_settlements_no_truncate
    BEFORE TRUNCATE ON settlements
    FOR EACH STATEMENT EXECUTE FUNCTION reject_append_only_change();

CREATE TRIGGER trg_idempotency_keys_append_only
    BEFORE UPDATE OR DELETE ON idempotency_keys
    FOR EACH ROW EXECUTE FUNCTION reject_append_only_change();

CREATE TRIGGER trg_idempotency_keys_no_truncate
    BEFORE TRUNCATE ON idempotency_keys
    FOR EACH STATEMENT EXECUTE FUNCTION reject_append_only_change();

-- Lista de títulos pendentes do painel (GET /receivables?status=PENDING), mais recentes primeiro. Parcial: os
-- liquidados, que são a maioria com o tempo, não entram no índice.
CREATE INDEX ix_receivables_pending_created_at ON receivables (created_at DESC) WHERE status = 'PENDING';
