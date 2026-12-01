package dev.matheus.creditengine.domain.fx;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;

/** Borda da janela de validade da SPEC P7: até 4 h vale, um segundo depois não. */
class FxQuoteTest {

    private static final Duration MAX_AGE = Duration.ofHours(4);
    private static final Instant VALID_FROM = Instant.parse("2026-01-15T12:00:00Z");

    private final FxQuote quote = new FxQuote(UUID.randomUUID(),
            new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal("5.4321")), VALID_FROM, FxRateSource.MOCK);

    @Test
    void quoteExactlyAtMaxAgeIsStillFresh() {
        assertThat(quote.isFreshAt(VALID_FROM.plus(MAX_AGE), MAX_AGE)).isTrue();
    }

    @Test
    void quoteOneSecondPastMaxAgeIsStale() {
        assertThat(quote.isFreshAt(VALID_FROM.plus(MAX_AGE).plusSeconds(1), MAX_AGE)).isFalse();
    }
}
