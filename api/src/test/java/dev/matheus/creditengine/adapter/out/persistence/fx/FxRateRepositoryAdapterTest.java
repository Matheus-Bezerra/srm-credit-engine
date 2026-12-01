package dev.matheus.creditengine.adapter.out.persistence.fx;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.matheus.creditengine.ApiIntegrationTest;
import dev.matheus.creditengine.application.port.out.persistence.FxRateRepository;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.fx.FxQuote;
import dev.matheus.creditengine.domain.fx.FxRateSource;

/** O INSERT ... ON CONFLICT e a consulta da vigente contra o Postgres real (enums nativos, timestamptz). */
class FxRateRepositoryAdapterTest extends ApiIntegrationTest {

    private static final Instant WINDOW = Instant.parse("2026-01-15T15:00:00Z");

    @Autowired
    private FxRateRepository repository;

    @Test
    void samePublicationIsStoredOnlyOnce() {
        assertThat(repository.saveIfAbsent(quote("5.4300", WINDOW))).isTrue();
        assertThat(repository.saveIfAbsent(quote("5.4300", WINDOW))).isFalse();

        Integer rows = jdbc.sql("SELECT count(*) FROM fx_rates").query(Integer.class).single();
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void currentIgnoresQuotesValidOnlyInTheFuture() {
        repository.saveIfAbsent(quote("5.4300", WINDOW.minusSeconds(900)));
        repository.saveIfAbsent(quote("9.9999", WINDOW.plusSeconds(900)));

        FxQuote current = repository.findCurrent(Currency.USD, Currency.BRL, WINDOW).orElseThrow();

        assertThat(current.rate().rate()).isEqualByComparingTo("5.4300");
        assertThat(current.validFrom()).isEqualTo(WINDOW.minusSeconds(900));
        assertThat(current.source()).isEqualTo(FxRateSource.MOCK);
    }

    private static FxQuote quote(String rate, Instant validFrom) {
        return new FxQuote(UUID.randomUUID(), new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal(rate)),
                validFrom, FxRateSource.MOCK);
    }
}
