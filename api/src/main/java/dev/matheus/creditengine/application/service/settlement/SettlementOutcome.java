package dev.matheus.creditengine.application.service.settlement;

import dev.matheus.creditengine.domain.settlement.Settlement;

/** @param replayed {@code true} se a liquidação já existia e foi devolvida pela chave de idempotência */
public record SettlementOutcome(Settlement settlement, boolean replayed) {
}
