package dev.matheus.creditengine.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class ExchangeRateTest {

    private static final ExchangeRate USD_BRL = new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal("5.4321"));

    @Test
    void convertsRoundedBrlToUsdDividingByReaisPerDollar() {
        // C3: o VP em BRL já arredondado, dividido pela cotação, arredondado de novo (SPEC P5).
        Money usd = USD_BRL.convert(new Money(new BigDecimal("92859.94"), Currency.BRL));

        assertThat(usd).isEqualTo(new Money(new BigDecimal("17094.67"), Currency.USD));
    }

    @Test
    void refusesToConvertMoneyThatIsNotInTheQuoteCurrency() {
        assertThatThrownBy(() -> USD_BRL.convert(new Money(BigDecimal.TEN, Currency.USD)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNonPositiveRateAndSameCurrencyPair() {
        assertThatThrownBy(() -> new ExchangeRate(Currency.USD, Currency.BRL, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExchangeRate(Currency.BRL, Currency.BRL, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
