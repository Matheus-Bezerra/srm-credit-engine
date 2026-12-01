package dev.matheus.creditengine.application.service.settlement;

import java.util.UUID;

/**
 * Resultado de um item do lote: a liquidação ou o erro, nunca os dois. O erro é guardado como valor, e não lançado,
 * porque um item ruim não pode interromper os outros (SPEC P9).
 */
public record BatchItemResult(UUID receivableId, SettlementOutcome outcome, RuntimeException error) {

    public static BatchItemResult success(UUID receivableId, SettlementOutcome outcome) {
        return new BatchItemResult(receivableId, outcome, null);
    }

    public static BatchItemResult failure(UUID receivableId, RuntimeException error) {
        return new BatchItemResult(receivableId, null, error);
    }

    public boolean succeeded() {
        return error == null;
    }
}
