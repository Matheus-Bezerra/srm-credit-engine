package dev.matheus.creditengine.application.port.out.fx;

import java.time.Instant;
import java.util.Objects;

import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.fx.FxRateSource;

/** Cotação como o provedor a entrega, antes de ser gravada (ainda sem id). */
public record ProvidedRate(ExchangeRate rate, Instant validFrom, FxRateSource source) {

    public ProvidedRate {
        Objects.requireNonNull(rate, "rate");
        Objects.requireNonNull(validFrom, "validFrom");
        Objects.requireNonNull(source, "source");
    }
}
