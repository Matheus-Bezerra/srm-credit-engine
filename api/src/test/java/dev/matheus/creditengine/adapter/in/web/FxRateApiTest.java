package dev.matheus.creditengine.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

import dev.matheus.creditengine.ApiIntegrationTest;
import dev.matheus.creditengine.application.port.out.fx.ProvidedRate;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.fx.FxRateSource;

class FxRateApiTest extends ApiIntegrationTest {

    @Test
    void manualQuoteIsCreatedAndBecomesCurrent() {
        register("\"5.4321\"", "\"2026-01-15T11:30:00\"")
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.validFrom").isEqualTo("2026-01-15T11:30:00")
                .jsonPath("$.rate").isEqualTo("5.4321")
                .jsonPath("$.source").isEqualTo("MANUAL");

        http.get().uri("/fx-rates/current").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.rate").isEqualTo("5.4321")
                .jsonPath("$.validFrom").isEqualTo("2026-01-15T11:30:00");
    }

    @Test
    void validFromIsReadAsBrasiliaTimeAndStoredAsTheSameInstant() {
        register("\"5.4321\"", "\"2026-01-15T11:30:00\"").expectStatus().isCreated();

        // 11:30 em Brasília (-03:00) é 14:30 em UTC: o mesmo instante, que o Postgres guarda normalizado.
        Boolean sameInstant = jdbc.sql("SELECT valid_from = TIMESTAMPTZ '2026-01-15T14:30:00Z' FROM fx_rates")
                .query(Boolean.class).single();
        assertThat(sameInstant).isTrue();
    }

    @Test
    void validFromWithNanosecondsIsTruncatedToTheDatabasePrecision() {
        // O Postgres guarda microssegundos; o que devolvemos é o que ficou gravado, não os 9 dígitos enviados.
        register("\"5.4321\"", "\"2026-01-15T11:30:00.123456789\"")
                .expectStatus().isCreated()
                .expectBody().jsonPath("$.validFrom").isEqualTo("2026-01-15T11:30:00.123456");
    }

    @Test
    void validFromWithOffsetIsRejectedInsteadOfSilentlyMisread() {
        // Aceitar o "Z" em silêncio gravaria 14:30 de Brasília, 3 horas errado.
        register("\"5.4321\"", "\"2026-01-15T14:30:00Z\"")
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.detail").isEqualTo("O campo 'validFrom' tem valor ou formato inválido");
    }

    @Test
    void providerQuoteIsPersistedOncePerWindow() {
        // doReturn, não when(...): when() chamaria o stub da base, que lança exceção.
        doReturn(new ProvidedRate(
                new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal("5.4300")),
                Instant.parse("2026-01-15T15:00:00Z"), FxRateSource.MOCK))
                .when(fxRateProvider).fetchRate(any(), any());

        http.get().uri("/fx-rates/current").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.source").isEqualTo("MOCK");
        http.get().uri("/fx-rates/current").exchange().expectStatus().isOk();

        Integer rows = jdbc.sql("SELECT count(*) FROM fx_rates").query(Integer.class).single();
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void sameValidFromTwiceIsConflict() {
        register("\"5.4321\"", "\"2026-01-15T11:30:00\"").expectStatus().isCreated();

        register("\"5.5000\"", "\"2026-01-15T11:30:00\"")
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.title").isEqualTo("Cotação já registrada");
    }

    @Test
    void validFromInTheFutureIsUnprocessable() {
        register("\"5.4321\"", "\"2026-01-15T12:00:01\"")
                .expectStatus().isEqualTo(422);
    }

    @Test
    void zeroRateIsBadRequest() {
        register("\"0\"", "null")
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.errors[0].field").isEqualTo("rate");
    }

    @Test
    void unsupportedPairIsUnprocessable() {
        http.get().uri("/fx-rates/current?base=BRL&quote=USD").exchange()
                .expectStatus().isEqualTo(422);
    }

    private ResponseSpec register(String rateJson, String validFromJson) {
        return http.post()
                .uri("/fx-rates")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"baseCurrency": "USD", "quoteCurrency": "BRL", "rate": %s, "validFrom": %s}
                        """.formatted(rateJson, validFromJson))
                .exchange();
    }
}
