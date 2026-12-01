package dev.matheus.creditengine.application.port.out.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface BaseRateRepository {

    /** Taxa base mensal vigente no instante: a de maior {@code validFrom} menor ou igual a {@code at} (SPEC P2). */
    Optional<BigDecimal> findCurrent(Instant at);
}
