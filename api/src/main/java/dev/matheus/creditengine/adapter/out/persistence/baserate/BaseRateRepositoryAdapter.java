package dev.matheus.creditengine.adapter.out.persistence.baserate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import dev.matheus.creditengine.application.port.out.persistence.BaseRateRepository;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
class BaseRateRepositoryAdapter implements BaseRateRepository {

    private final BaseRateJpaRepository jpa;

    @Override
    public Optional<BigDecimal> findCurrent(Instant at) {
        // NUMERIC(12,8) volta como 0.01000000; o motor compara por valor, então a escala não importa.
        return jpa.findFirstByValidFromLessThanEqualOrderByValidFromDesc(at).map(BaseRateEntity::getRate);
    }
}
