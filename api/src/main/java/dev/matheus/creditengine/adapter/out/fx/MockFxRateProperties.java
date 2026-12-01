package dev.matheus.creditengine.adapter.out.fx;

import java.time.Duration;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Injeção de falhas no provedor simulado, para exercitar timeout, retry e circuit breaker sem um serviço externo.
 *
 * @param latency     atraso de cada chamada (acima do timeout = toda chamada estoura)
 * @param failureRate fração das chamadas que falham, de 0 a 1 (probabilidade, não valor financeiro)
 */
@Validated
@ConfigurationProperties("fx.mock")
public record MockFxRateProperties(@NotNull Duration latency,
                                   @DecimalMin("0.0") @DecimalMax("1.0") double failureRate) {
}
