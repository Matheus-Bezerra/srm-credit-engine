package dev.matheus.creditengine.application.port.out.persistence;

import java.time.Instant;
import java.util.Optional;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.fx.FxQuote;

public interface FxRateRepository {

    /**
     * Grava a cotação, a menos que o par já tenha uma com o mesmo {@code validFrom}. O mock publica uma cotação por
     * janela de 15 min e várias requisições na mesma janela tentam gravá-la; só a primeira grava.
     *
     * @return {@code true} se gravou, {@code false} se já existia
     */
    boolean saveIfAbsent(FxQuote quote);

    /** Cotação vigente no instante: a de maior {@code validFrom} menor ou igual a {@code at} (SPEC P6). */
    Optional<FxQuote> findCurrent(Currency base, Currency quote, Instant at);
}
