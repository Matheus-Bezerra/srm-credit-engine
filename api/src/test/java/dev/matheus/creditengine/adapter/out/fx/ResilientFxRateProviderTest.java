package dev.matheus.creditengine.adapter.out.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.matheus.creditengine.application.port.out.fx.FxProviderUnavailableException;
import dev.matheus.creditengine.application.port.out.fx.FxRateProvider;
import dev.matheus.creditengine.application.port.out.fx.ProvidedRate;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.fx.FxRateSource;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.timelimiter.TimeLimiter;

/**
 * Prova a composição Retry(CircuitBreaker(TimeLimiter(chamada))) com um provedor falso que conta as chamadas. Os
 * limites aqui são pequenos para o teste ser rápido; os de produção estão no application.yml.
 */
class ResilientFxRateProviderTest {

    private static final ProvidedRate RATE = new ProvidedRate(
            new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal("5.4321")),
            Instant.parse("2026-01-15T12:00:00Z"), FxRateSource.MOCK);

    private final AtomicInteger calls = new AtomicInteger();
    private ResilientFxRateProvider provider;

    @AfterEach
    void close() {
        provider.close();
    }

    @Test
    void slowProviderTimesOutOnEveryAttempt() {
        provider = resilient(() -> {
            sleep(Duration.ofMillis(500));
            return RATE;
        });

        assertThatThrownBy(() -> provider.fetchRate(Currency.USD, Currency.BRL))
                .isInstanceOf(FxProviderUnavailableException.class)
                .hasMessageContaining("não respondeu em 50 ms")
                .hasCauseInstanceOf(TimeoutException.class);
        assertThat(calls).hasValue(2);
    }

    @Test
    void transientFailureIsRecoveredByRetry() {
        provider = resilient(() -> {
            if (calls.get() == 1) {
                throw new FxProviderUnavailableException("falha passageira");
            }
            return RATE;
        });

        assertThat(provider.fetchRate(Currency.USD, Currency.BRL)).isEqualTo(RATE);
        assertThat(calls).hasValue(2);
    }

    @Test
    void openCircuitStopsCallingTheProvider() {
        provider = resilient(() -> {
            throw new FxProviderUnavailableException("fora do ar");
        });

        // 1ª requisição: 2 tentativas falham e abrem o circuito (janela de 2 chamadas, 50%).
        assertThatThrownBy(() -> provider.fetchRate(Currency.USD, Currency.BRL))
                .isInstanceOf(FxProviderUnavailableException.class);
        assertThat(calls).hasValue(2);

        // 2ª requisição: recusada na hora, sem tocar no provedor e sem retry.
        assertThatThrownBy(() -> provider.fetchRate(Currency.USD, Currency.BRL))
                .isInstanceOf(FxProviderUnavailableException.class)
                .hasMessageContaining("Circuito")
                .hasCauseInstanceOf(CallNotPermittedException.class);
        assertThat(calls).hasValue(2);
    }

    @Test
    void programmingErrorIsNeitherRetriedNorDisguisedAsUnavailability() {
        provider = resilient(() -> {
            throw new IllegalArgumentException("par não suportado");
        });

        assertThatThrownBy(() -> provider.fetchRate(Currency.USD, Currency.BRL))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(calls).hasValue(1);
    }

    private ResilientFxRateProvider resilient(Supplier<ProvidedRate> behaviour) {
        FxRateProvider fake = (base, quote) -> {
            calls.incrementAndGet();
            return behaviour.get();
        };
        CircuitBreaker circuitBreaker = CircuitBreaker.of("test", CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMinutes(1))
                .recordExceptions(FxProviderUnavailableException.class, TimeoutException.class)
                .build());
        Retry retry = Retry.of("test", RetryConfig.custom()
                .maxAttempts(2)
                .waitDuration(Duration.ofMillis(1))
                .retryExceptions(FxProviderUnavailableException.class, TimeoutException.class)
                .build());
        return new ResilientFxRateProvider(fake, TimeLimiter.of(Duration.ofMillis(50)), circuitBreaker, retry);
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
