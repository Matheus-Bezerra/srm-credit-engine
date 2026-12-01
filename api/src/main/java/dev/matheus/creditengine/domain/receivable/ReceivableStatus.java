package dev.matheus.creditengine.domain.receivable;

/** Ciclo de vida do título (SPEC P9). Espelha o enum {@code receivable_status} do banco. */
public enum ReceivableStatus {
    /** Cadastrado, aguardando liquidação. */
    PENDING,
    /** Liquidado: o fundo pagou o cedente. Não volta a PENDING; correção seria estorno (fora do escopo). */
    SETTLED
}
