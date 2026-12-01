package dev.matheus.creditengine.application.port.out.persistence;

import java.util.Optional;
import java.util.UUID;

import dev.matheus.creditengine.domain.settlement.Settlement;

public interface SettlementRepository {

    /**
     * Grava a liquidação e a chave de idempotência que a criou. Chamado dentro da transação da liquidação: as duas
     * linhas entram juntas com o novo status do recebível, ou nenhuma entra.
     *
     * @throws ConcurrentUpdateException se o recebível já tem liquidação ou a chave já foi usada
     */
    void add(Settlement settlement, String idempotencyKey, String requestHash);

    Optional<Settlement> findById(UUID id);

    Optional<IdempotencyRecord> findByIdempotencyKey(String idempotencyKey);

    /** O que a chave guarda: o hash do pedido original e a liquidação que ele criou. */
    record IdempotencyRecord(String requestHash, UUID settlementId) {
    }
}
