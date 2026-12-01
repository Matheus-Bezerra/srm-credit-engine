package dev.matheus.creditengine.adapter.out.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import dev.matheus.creditengine.application.port.out.fx.FxProviderUnavailableException;
import dev.matheus.creditengine.application.port.out.fx.ProvidedRate;
import dev.matheus.creditengine.domain.Currency;

class MockFxRateProviderTest {

    private static final MockFxRateProperties HEALTHY = new MockFxRateProperties(Duration.ZERO, 0);

    @Test
    void sameWindowPublishesSameRateWithValidFromAtWindowStart() {
        ProvidedRate first = fetchAt("2026-01-15T12:01:00Z", HEALTHY);
        ProvidedRate second = fetchAt("2026-01-15T12:14:59Z", HEALTHY);

        assertThat(first.validFrom()).isEqualTo(Instant.parse("2026-01-15T12:00:00Z"));
        assertThat(second).isEqualTo(first);
    }

    @Test
    void nextWindowPublishesNewQuoteWithinExpectedBand() {
        ProvidedRate next = fetchAt("2026-01-15T12:15:00Z", HEALTHY);

        assertThat(next.validFrom()).isEqualTo(Instant.parse("2026-01-15T12:15:00Z"));
        assertThat(next.rate().rate()).isBetween(new BigDecimal("5.38"), new BigDecimal("5.48"));
    }

    @Test
    void failureRateOfOneAlwaysFails() {
        assertThatThrownBy(() -> fetchAt("2026-01-15T12:00:00Z", new MockFxRateProperties(Duration.ZERO, 1)))
                .isInstanceOf(FxProviderUnavailableException.class);
    }

    private static ProvidedRate fetchAt(String instant, MockFxRateProperties properties) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
        return new MockFxRateProvider(properties, clock).fetchRate(Currency.USD, Currency.BRL);
    }
}
