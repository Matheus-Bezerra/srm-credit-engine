package dev.matheus.creditengine.adapter.in.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import dev.matheus.creditengine.ApiIntegrationTest;
import dev.matheus.creditengine.application.port.out.fx.ProvidedRate;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.fx.FxRateSource;

/** O job, ligado de verdade: prova a fiação (@EnableScheduling, propriedades) gravando a cotação sem nenhuma requisição. */
@TestPropertySource(properties = {"fx.scheduler.enabled=true", "fx.scheduler.interval=200ms",
        "fx.scheduler.initial-delay=1s"})
// O atraso inicial dá tempo ao @BeforeEach de configurar o provedor falso; sem ele o primeiro ciclo roda na subida
// do contexto, com o mock ainda devolvendo null (NullPointerException registrado pelo agendador).
// Fecha o contexto ao terminar: sem isto o job continuaria disparando a cada 200 ms durante o resto da suíte.
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class FxRateRefreshJobWiringTest extends ApiIntegrationTest {

    @Test
    void jobStoresTheProviderQuoteWithoutAnyRequest() {
        doReturn(new ProvidedRate(
                new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal("5.4300")),
                Instant.parse("2026-01-15T15:00:00Z"), FxRateSource.MOCK))
                .when(fxRateProvider).fetchRate(any(), any());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            Integer rows = jdbc.sql("SELECT count(*) FROM fx_rates WHERE source = 'MOCK'")
                    .query(Integer.class).single();
            assertThat(rows).isEqualTo(1);
        });
    }
}
