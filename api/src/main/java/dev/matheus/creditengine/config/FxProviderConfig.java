package dev.matheus.creditengine.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.matheus.creditengine.adapter.out.fx.MockFxRateProperties;
import dev.matheus.creditengine.adapter.out.fx.MockFxRateProvider;
import dev.matheus.creditengine.adapter.out.fx.ResilientFxRateProvider;
import dev.matheus.creditengine.application.port.out.fx.FxRateProvider;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;

/**
 * Monta a única implementação da porta: o mock decorado com resiliência. Os parâmetros de timeout, retry e circuito
 * ficam no {@code application.yml} (instância {@value #INSTANCE}); os registros do Resilience4j publicam as métricas
 * no Micrometer.
 */
@Configuration(proxyBeanMethods = false)
class FxProviderConfig {

    static final String INSTANCE = "fxProvider";

    // O Spring chama close() no desligamento (método inferido), encerrando o executor de threads virtuais.
    @Bean
    ResilientFxRateProvider fxRateProvider(MockFxRateProperties mockProperties, Clock clock,
                                           TimeLimiterRegistry timeLimiters,
                                           CircuitBreakerRegistry circuitBreakers,
                                           RetryRegistry retries) {
        FxRateProvider mock = new MockFxRateProvider(mockProperties, clock);
        return new ResilientFxRateProvider(mock,
                timeLimiters.timeLimiter(INSTANCE),
                circuitBreakers.circuitBreaker(INSTANCE),
                retries.retry(INSTANCE));
    }
}
