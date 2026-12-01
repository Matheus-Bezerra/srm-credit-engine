package dev.matheus.creditengine.adapter.out.persistence.receivable;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.receivable.Receivable;
import dev.matheus.creditengine.domain.receivable.ReceivableStatus;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "receivables")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class ReceivableEntity {

    @Id
    private UUID id;

    @Column(name = "assignor_id", nullable = false)
    private UUID assignorId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private ReceivableType type;

    @Column(name = "face_value", nullable = false, precision = 19, scale = 2)
    private BigDecimal faceValue;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private ReceivableStatus status;

    /**
     * Optimistic lock (SPEC P11): todo UPDATE sai como {@code ... WHERE id = ? AND version = ?}. {@code null} num
     * objeto novo diz ao Spring Data que é INSERT (o id é atribuído por nós, então ele não teria como saber).
     */
    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    static ReceivableEntity newFrom(Receivable receivable) {
        ReceivableEntity entity = new ReceivableEntity();
        entity.id = receivable.id();
        entity.assignorId = receivable.assignorId();
        entity.type = receivable.type();
        entity.faceValue = receivable.faceValue().amount();
        entity.dueDate = receivable.dueDate();
        entity.status = receivable.status();
        entity.createdAt = receivable.createdAt();
        entity.updatedAt = receivable.createdAt();
        return entity;
    }

    /** Só o status e o horário mudam depois do cadastro; o resto do título é fixo. */
    void changeStatus(ReceivableStatus newStatus, Instant at) {
        this.status = newStatus;
        this.updatedAt = at;
    }

    Receivable toDomain() {
        return new Receivable(id, assignorId, type, new Money(faceValue, Currency.BRL), dueDate, status, version,
                createdAt);
    }
}
