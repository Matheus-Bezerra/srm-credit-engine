package dev.matheus.creditengine.domain.fx;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import dev.matheus.creditengine.domain.ExchangeRate;

/**
 * Cotação registrada: a taxa, desde quando vale e de onde veio. É o que a liquidação congela e grava (SPEC P6).
 */
public record FxQuote(UUID id, ExchangeRate rate, Instant validFrom, FxRateSource source) {

    public FxQuote {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(rate, "rate");
        Objects.requireNonNull(validFrom, "validFrom");
        Objects.requireNonNull(source, "source");
    }

    /**
     * A cotação ainda serve para pagar se tem no máximo {@code maxAge} (SPEC P7). Exatamente no limite ainda vale:
     * a janela é "até 4 h", não "menos de 4 h".
     */
    public boolean isFreshAt(Instant now, Duration maxAge) {
        return !validFrom.plus(maxAge).isBefore(now);
    }
}
