package dev.matheus.creditengine.domain.exception;

import java.time.LocalDate;

/** Vencimento na data da liquidação ou antes dela: não há prazo a descontar (SPEC P1, resposta 422). */
public class NonPositiveTermException extends RuntimeException {

    public NonPositiveTermException(LocalDate settlementDate, LocalDate dueDate) {
        super("O vencimento (" + dueDate + ") deve ser posterior à data da liquidação (" + settlementDate + ")");
    }
}
