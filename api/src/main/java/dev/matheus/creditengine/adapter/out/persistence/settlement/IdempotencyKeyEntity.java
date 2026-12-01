package dev.matheus.creditengine.adapter.out.persistence.settlement;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Immutable
@Table(name = "idempotency_keys")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class IdempotencyKeyEntity {

    @Id
    @Column(name = "idempotency_key")
    private String key;

    @Column(name = "request_hash", nullable = false, length = 64, columnDefinition = "bpchar(64)")
    private String requestHash;

    @Column(name = "settlement_id", nullable = false)
    private UUID settlementId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    IdempotencyKeyEntity(String key, String requestHash, UUID settlementId, Instant createdAt) {
        this.key = key;
        this.requestHash = requestHash;
        this.settlementId = settlementId;
        this.createdAt = createdAt;
    }
}
