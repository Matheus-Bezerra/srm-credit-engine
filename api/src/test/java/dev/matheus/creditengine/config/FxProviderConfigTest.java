package dev.matheus.creditengine.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.matheus.creditengine.ApiIntegrationTest;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;

/** Prova que o application.yml chega ao Resilience4j: um erro de digitação na chave seria ignorado em silêncio. */
class FxProviderConfigTest extends ApiIntegrationTest {

    @Autowired
    private RetryRegistry retries;

    @Test
    void retryUsesTwoRetriesWithExponentialBackoff() {
        Retry retry = retries.retry("fxProvider");

        assertThat(retry.getRetryConfig().getMaxAttempts()).isEqualTo(3);
        var wait = retry.getRetryConfig().getIntervalBiFunction();
        assertThat(wait.apply(1, io.github.resilience4j.core.functions.Either.right(null))).isEqualTo(200L);
        assertThat(wait.apply(2, io.github.resilience4j.core.functions.Either.right(null))).isEqualTo(400L);
    }
}
