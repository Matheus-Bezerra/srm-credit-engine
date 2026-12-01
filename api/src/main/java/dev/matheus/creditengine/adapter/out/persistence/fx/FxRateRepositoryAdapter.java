package dev.matheus.creditengine.adapter.out.persistence.fx;

import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import dev.matheus.creditengine.application.port.out.persistence.FxRateRepository;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.fx.FxQuote;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
class FxRateRepositoryAdapter implements FxRateRepository {

    private final FxRateJpaRepository jpa;

    @Override
    public boolean saveIfAbsent(FxQuote quote) {
        ExchangeRate rate = quote.rate();
        return jpa.insertIfAbsent(quote.id(), rate.base().name(), rate.quote().name(), rate.rate(),
                quote.validFrom(), quote.source().name()) == 1;
    }

    @Override
    public Optional<FxQuote> findCurrent(Currency base, Currency quote, Instant at) {
        return jpa.findFirstByBaseCurrencyAndQuoteCurrencyAndValidFromLessThanEqualOrderByValidFromDesc(base, quote, at)
                .map(FxRateRepositoryAdapter::toDomain);
    }

    private static FxQuote toDomain(FxRateEntity entity) {
        return new FxQuote(entity.getId(),
                new ExchangeRate(entity.getBaseCurrency(), entity.getQuoteCurrency(), entity.getRate()),
                entity.getValidFrom(),
                entity.getSource());
    }
}
