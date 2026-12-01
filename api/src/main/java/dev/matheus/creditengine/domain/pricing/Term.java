package dev.matheus.creditengine.domain.pricing;

import java.math.BigDecimal;
import java.math.MathContext;

/** Prazo do desconto em dias corridos, expresso em meses comerciais de 30 dias (SPEC P1). */
public record Term(int days) {

    static final int DAYS_PER_MONTH = 30;

    public Term {
        if (days <= 0) {
            throw new IllegalArgumentException("Prazo deve ser positivo: " + days);
        }
    }

    public boolean isWholeMonths() {
        return days % DAYS_PER_MONTH == 0;
    }

    public int wholeMonths() {
        if (!isWholeMonths()) {
            throw new IllegalStateException("Prazo de " + days + " dias não é um número inteiro de meses");
        }
        return days / DAYS_PER_MONTH;
    }

    /** Prazo em meses, fracionário quando necessário (31 dias = 1,0333... mês). */
    public BigDecimal months() {
        return BigDecimal.valueOf(days).divide(BigDecimal.valueOf(DAYS_PER_MONTH), MathContext.DECIMAL128);
    }
}
