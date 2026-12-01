package dev.matheus.creditengine.adapter.out.persistence.settlement;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.stereotype.Repository;

import dev.matheus.creditengine.application.port.out.persistence.ConcurrentUpdateException;
import dev.matheus.creditengine.application.port.out.persistence.SettlementRepository;
import dev.matheus.creditengine.domain.settlement.Settlement;
import lombok.RequiredArgsConstructor;

/**
 * Grava pelo {@link EntityManager}, com {@code persist}: o id é nosso, e um {@code save} do Spring Data faria um
 * SELECT antes para decidir entre INSERT e UPDATE. Aqui só existe INSERT.
 */
@Repository
@RequiredArgsConstructor
class SettlementRepositoryAdapter implements SettlementRepository {

    /** Constraints que significam "outra transação chegou antes"; qualquer outra violação é bug e sobe como está. */
    private static final Set<String> RACE_CONSTRAINTS = Set.of("uk_settlements_receivable", "idempotency_keys_pkey");

    private final EntityManager entityManager;

    @Override
    public void add(Settlement settlement, String idempotencyKey, String requestHash) {
        try {
            entityManager.persist(SettlementEntity.from(settlement));
            entityManager.persist(new IdempotencyKeyEntity(idempotencyKey, requestHash, settlement.id(),
                    settlement.settledAt()));
            entityManager.flush();
        } catch (RuntimeException e) {
            if (isRace(e)) {
                throw new ConcurrentUpdateException("Liquidação ou chave já gravadas por outra transação", e);
            }
            throw e;
        }
    }

    @Override
    public Optional<Settlement> findById(UUID id) {
        return Optional.ofNullable(entityManager.find(SettlementEntity.class, id)).map(SettlementEntity::toDomain);
    }

    @Override
    public Optional<IdempotencyRecord> findByIdempotencyKey(String idempotencyKey) {
        return Optional.ofNullable(entityManager.find(IdempotencyKeyEntity.class, idempotencyKey))
                .map(entity -> new IdempotencyRecord(entity.getRequestHash(), entity.getSettlementId()));
    }

    private static boolean isRace(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return RACE_CONSTRAINTS.contains(violation.getConstraintName());
            }
        }
        return false;
    }
}
