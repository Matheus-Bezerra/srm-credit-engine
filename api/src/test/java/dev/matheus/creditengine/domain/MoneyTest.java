package dev.matheus.creditengine.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTest {

    // Empates exatos vão para o dígito par; HALF_UP daria 0.13 e 2.35 nos dois primeiros.
    @ParameterizedTest
    @CsvSource({
            "0.125, 0.12",
            "2.345, 2.34",
            "0.135, 0.14",
            "2.3451, 2.35"   // acima do meio não é empate: sobe
    })
    void roundsHalfEvenOnlyThroughExplicitFactory(String raw, String expected) {
        assertThat(Money.rounded(new BigDecimal(raw), Currency.BRL).amount())
                .isEqualTo(new BigDecimal(expected));
    }

    @Test
    void rejectsMoreThanTwoDecimalPlacesInsteadOfRoundingSilently() {
        assertThatThrownBy(() -> new Money(new BigDecimal("10.001"), Currency.BRL))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void normalizesScaleSoEqualAmountsAreEqual() {
        assertThat(new Money(new BigDecimal("100"), Currency.BRL))
                .isEqualTo(new Money(new BigDecimal("100.00"), Currency.BRL));
    }

    @Test
    void refusesToSubtractDifferentCurrencies() {
        Money brl = new Money(new BigDecimal("10.00"), Currency.BRL);
        Money usd = new Money(new BigDecimal("1.00"), Currency.USD);

        assertThatThrownBy(() -> brl.minus(usd)).isInstanceOf(IllegalArgumentException.class);
    }
}
