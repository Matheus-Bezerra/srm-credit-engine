package dev.matheus.creditengine.domain.receivable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;

/**
 * Título comprado do cedente: valor de face sempre em BRL (SPEC P13) e vencimento. Os dados do título não mudam
 * depois do cadastro; só o status avança.
 *
 * @param version versão lida do banco (optimistic lock, SPEC P11). A liquidação confere que ela não mudou entre a
 *                leitura e a gravação. Um título recém-cadastrado começa em 0.
 */
public record Receivable(UUID id,
                         UUID assignorId,
                         ReceivableType type,
                         Money faceValue,
                         LocalDate dueDate,
                         ReceivableStatus status,
                         long version,
                         Instant createdAt) {

    public Receivable {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(assignorId, "assignorId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(faceValue, "faceValue");
        Objects.requireNonNull(dueDate, "dueDate");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        if (faceValue.currency() != Currency.BRL || !faceValue.isPositive()) {
            throw new IllegalArgumentException("O valor de face deve ser positivo e em BRL: " + faceValue);
        }
    }

    /** Título novo, pendente. As regras que dependem de fora (cedente existe, vencimento futuro) são da aplicação. */
    public static Receivable register(UUID assignorId, ReceivableType type, Money faceValue, LocalDate dueDate,
                                      Instant createdAt) {
        return new Receivable(UUID.randomUUID(), assignorId, type, faceValue, dueDate, ReceivableStatus.PENDING, 0,
                createdAt);
    }

    /**
     * O mesmo título, liquidado. A versão não muda aqui: quem a incrementa é o banco, no UPDATE que confere a versão
     * lida (optimistic lock).
     *
     * @throws ReceivableAlreadySettledException se já estava liquidado
     */
    public Receivable settle() {
        if (status == ReceivableStatus.SETTLED) {
            throw new ReceivableAlreadySettledException(id);
        }
        return new Receivable(id, assignorId, type, faceValue, dueDate, ReceivableStatus.SETTLED, version, createdAt);
    }
}
