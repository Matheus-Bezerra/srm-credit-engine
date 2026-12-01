package dev.matheus.creditengine.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Valor monetário com 2 casas decimais e moeda.
 *
 * <p>O construtor recusa mais de 2 casas em vez de arredondar: arredondar em silêncio esconderia um cálculo
 * intermediário vazando para cá. O único ponto de arredondamento é {@link #rounded}, chamado no fim do cálculo
 * (SPEC P5).
 */
public record Money(BigDecimal amount, Currency currency) {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

    public Money {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
        if (amount.scale() > SCALE) {
            throw new IllegalArgumentException(
                    "Valor monetário com mais de " + SCALE + " casas decimais: " + amount.toPlainString());
        }
        amount = amount.setScale(SCALE);
    }

    /** Arredonda um resultado de cálculo para centavos (half-even). */
    public static Money rounded(BigDecimal raw, Currency currency) {
        Objects.requireNonNull(raw, "raw");
        return new Money(raw.setScale(SCALE, ROUNDING), currency);
    }

    public Money minus(Money other) {
        if (currency != other.currency) {
            throw new IllegalArgumentException("Não é possível subtrair " + other.currency + " de " + currency);
        }
        return new Money(amount.subtract(other.amount), currency);
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }
}
