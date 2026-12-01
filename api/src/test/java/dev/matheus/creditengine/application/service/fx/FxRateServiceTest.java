package dev.matheus.creditengine.application.service.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import dev.matheus.creditengine.application.port.out.fx.FxProviderUnavailableException;
import dev.matheus.creditengine.application.port.out.fx.FxRateProvider;
import dev.matheus.creditengine.application.port.out.fx.ProvidedRate;
import dev.matheus.creditengine.application.port.out.persistence.FxRateRepository;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.fx.FxQuote;
import dev.matheus.creditengine.domain.fx.FxRateSource;

/** Regras de escolha da cotação (SPEC P6 a P8), com provedor e repositório falsos. */
class FxRateServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-15T15:00:00Z");
    private static final FxRateSettings SETTINGS = new FxRateSettings(Duration.ofHours(4), Duration.ofMinutes(15));

    private final InMemoryFxRateRepository repository = new InMemoryFxRateRepository();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void providerQuoteIsPersistedAndReturned() {
        FxRateService service = service((base, quote) -> provided("5.4300", NOW.minusSeconds(60)));

        FxQuote current = service.currentRate(Currency.USD, Currency.BRL);

        assertThat(current.rate().rate()).isEqualByComparingTo("5.4300");
        assertThat(current.source()).isEqualTo(FxRateSource.MOCK);
        assertThat(repository.quotes).hasSize(1);
    }

    @Test
    void providerDownFallsBackToFreshPersistedQuote() {
        repository.saveIfAbsent(quote("5.4321", NOW.minus(Duration.ofHours(3)), FxRateSource.MOCK));
        FxRateService service = service(failingProvider());

        assertThat(service.currentRate(Currency.USD, Currency.BRL).rate().rate()).isEqualByComparingTo("5.4321");
    }

    @Test
    void providerDownWithStaleQuoteIsUnavailable() {
        repository.saveIfAbsent(quote("5.4321", NOW.minus(Duration.ofHours(5)), FxRateSource.MOCK));
        FxRateService service = service(failingProvider());

        assertThatThrownBy(() -> service.currentRate(Currency.USD, Currency.BRL))
                .isInstanceOf(FxRateUnavailableException.class)
                .hasMessageContaining("provedor de câmbio está indisponível");
    }

    @Test
    void quoteStoredWithinRefreshIntervalIsUsedWithoutCallingProvider() {
        repository.saveIfAbsent(quote("5.4321", NOW.minus(Duration.ofMinutes(14)), FxRateSource.MOCK));
        AtomicInteger calls = new AtomicInteger();
        FxRateService service = service((base, quote) -> {
            calls.incrementAndGet();
            return provided("5.4300", NOW);
        });

        assertThat(service.currentRate(Currency.USD, Currency.BRL).rate().rate()).isEqualByComparingTo("5.4321");
        assertThat(calls).hasValue(0);
    }

    @Test
    void manualQuoteNewerThanProviderPublicationWins() {
        repository.saveIfAbsent(quote("5.5000", NOW.minus(Duration.ofMinutes(20)), FxRateSource.MANUAL));
        FxRateService service = service((base, quote) -> provided("5.4300", NOW.minus(Duration.ofMinutes(30))));

        FxQuote current = service.currentRate(Currency.USD, Currency.BRL);

        assertThat(current.source()).isEqualTo(FxRateSource.MANUAL);
        assertThat(repository.quotes).hasSize(2);
    }

    @Test
    void manualQuoteInTheFutureIsRejected() {
        FxRateService service = service(failingProvider());

        assertThatThrownBy(() -> service.registerManual(Currency.USD, Currency.BRL, new BigDecimal("5.4321"),
                NOW.plusSeconds(1)))
                .isInstanceOf(InvalidFxRateException.class);
    }

    @Test
    void manualQuoteWithSameValidFromIsDuplicate() {
        FxRateService service = service(failingProvider());
        Instant validFrom = NOW.minusSeconds(60);
        service.registerManual(Currency.USD, Currency.BRL, new BigDecimal("5.4321"), validFrom);

        assertThatThrownBy(() -> service.registerManual(Currency.USD, Currency.BRL, new BigDecimal("5.5"), validFrom))
                .isInstanceOf(DuplicateFxRateException.class);
    }

    private FxRateService service(FxRateProvider provider) {
        return new FxRateService(provider, repository, SETTINGS, clock);
    }

    private static FxRateProvider failingProvider() {
        return (base, quote) -> {
            throw new FxProviderUnavailableException("fora do ar");
        };
    }

    private static ProvidedRate provided(String rate, Instant validFrom) {
        return new ProvidedRate(new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal(rate)), validFrom,
                FxRateSource.MOCK);
    }

    private static FxQuote quote(String rate, Instant validFrom, FxRateSource source) {
        return new FxQuote(UUID.randomUUID(), new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal(rate)),
                validFrom, source);
    }

    /** Mesmas regras do adapter real: única por (par, vigência) e vigente = maior vigência até o instante. */
    private static final class InMemoryFxRateRepository implements FxRateRepository {

        private final List<FxQuote> quotes = new ArrayList<>();

        @Override
        public boolean saveIfAbsent(FxQuote quote) {
            boolean exists = quotes.stream().anyMatch(q -> q.rate().base() == quote.rate().base()
                    && q.rate().quote() == quote.rate().quote() && q.validFrom().equals(quote.validFrom()));
            if (!exists) {
                quotes.add(quote);
            }
            return !exists;
        }

        @Override
        public Optional<FxQuote> findCurrent(Currency base, Currency quote, Instant at) {
            return quotes.stream()
                    .filter(q -> q.rate().base() == base && q.rate().quote() == quote && !q.validFrom().isAfter(at))
                    .max(Comparator.comparing(FxQuote::validFrom));
        }
    }
}
