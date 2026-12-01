package dev.matheus.creditengine.application.service.fx;

import java.time.Duration;

import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param maxAge          idade máxima de uma cotação para ainda ser usada em pagamento (SPEC P7, 4 h)
 * @param refreshInterval cotação gravada há menos tempo que isso é usada sem consultar o provedor; igual à janela
 *                        de publicação do mock (15 min), para não chamar o provedor a cada simulação
 */
@Validated
@ConfigurationProperties("fx.rates")
public record FxRateSettings(@NotNull Duration maxAge, @NotNull Duration refreshInterval) {
}
