package dev.matheus.creditengine.domain.pricing;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import dev.matheus.creditengine.domain.exception.NonPositiveTermException;

/**
 * Convenção de contagem do prazo. Hoje só existe dias corridos / 30 (SPEC P1); se o negócio pedir DU/252 (Q1),
 * entra uma nova constante aqui, sem mexer no motor.
 */
public enum TermConvention {

    /** Dias corridos entre a liquidação e o vencimento, em meses comerciais de 30 dias. */
    ACTUAL_OVER_30;

    public Term termBetween(LocalDate settlementDate, LocalDate dueDate) {
        long days = ChronoUnit.DAYS.between(settlementDate, dueDate);
        if (days <= 0) {
            throw new NonPositiveTermException(settlementDate, dueDate);
        }
        return new Term(Math.toIntExact(days));
    }
}
