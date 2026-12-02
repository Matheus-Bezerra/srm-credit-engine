package dev.matheus.creditengine.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

import dev.matheus.creditengine.ApiIntegrationTest;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;

/**
 * Simulação de ponta a ponta: HTTP, validação, taxa base do seed, cotação do banco e motor. Os golden cases C1 e C3
 * passam pela API inteira, com os valores como string no JSON.
 */
class PricingSimulationApiTest extends ApiIntegrationTest {

    @Test
    void goldenCaseC1InBrlThroughTheApi() {
        simulate("DUPLICATA_MERCANTIL", "\"100000.00\"", TODAY.plusDays(90).toString(), "BRL")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.settlementDate").isEqualTo("2026-01-15")
                .jsonPath("$.termDays").isEqualTo(90)
                .jsonPath("$.baseRate").isEqualTo("0.01")
                .jsonPath("$.spread").isEqualTo("0.015")
                .jsonPath("$.presentValueBrl").isEqualTo("92859.94")
                .jsonPath("$.discountBrl").isEqualTo("7140.06")
                .jsonPath("$.paidAmount").isEqualTo("92859.94")
                .jsonPath("$.fxRate").doesNotExist();
        // Pagamento em BRL não depende do câmbio (SPEC P8).
        verify(fxRateProvider, never()).fetchRate(any(), any());
    }

    @Test
    void goldenCaseC3InUsdUsesCurrentManualQuote() {
        insertManualQuote("5.4321", NOW.minus(Duration.ofHours(1)));

        simulate("DUPLICATA_MERCANTIL", "\"100000.00\"", TODAY.plusDays(90).toString(), "USD")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.paidAmount").isEqualTo("17094.67")
                .jsonPath("$.paymentCurrency").isEqualTo("USD")
                .jsonPath("$.presentValueBrl").isEqualTo("92859.94")
                .jsonPath("$.discountBrl").isEqualTo("7140.06")
                .jsonPath("$.fxRate.rate").isEqualTo("5.4321")
                .jsonPath("$.fxRate.source").isEqualTo("MANUAL")
                .jsonPath("$.fxRate.validFrom").isEqualTo("2026-01-15T11:00:00");
    }

    @Test
    void usdWithProviderDownAndStaleQuoteIsServiceUnavailable() {
        insertManualQuote("5.4321", NOW.minus(Duration.ofHours(5)));

        simulate("DUPLICATA_MERCANTIL", "\"100000.00\"", TODAY.plusDays(90).toString(), "USD")
                .expectStatus().isEqualTo(503)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Câmbio indisponível")
                .jsonPath("$.detail").value(String.class,
                        detail -> assertThat(detail).contains("15/01/2026 07:00:00"));
    }

    @Test
    void dueDateTodayIsUnprocessableEvenWithFxDown() {
        simulate("DUPLICATA_MERCANTIL", "\"100000.00\"", TODAY.toString(), "USD")
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Prazo inválido");
    }

    @Test
    void zeroFaceValueIsBadRequestPointingToTheField() {
        simulate("DUPLICATA_MERCANTIL", "\"0\"", TODAY.plusDays(30).toString(), "BRL")
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("faceValue")
                .jsonPath("$.errors[0].messages[0]").isEqualTo("deve ser maior que zero");
    }

    @Test
    void faceValueWithMoreThanTwoDecimalsIsBadRequest() {
        simulate("DUPLICATA_MERCANTIL", "\"1.234\"", TODAY.plusDays(30).toString(), "BRL")
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("faceValue");
    }

    @Test
    void unknownReceivableTypeIsBadRequestNamingTheField() {
        simulate("NOTA_PROMISSORIA", "\"100.00\"", TODAY.plusDays(30).toString(), "BRL")
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.detail").isEqualTo("O campo 'receivableType' tem valor ou formato inválido");
    }

    private ResponseSpec simulate(String type, String faceValueJson, String dueDate, String currency) {
        return http.post()
                .uri("/pricing/simulations")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"receivableType": "%s", "faceValue": %s, "dueDate": "%s", "paymentCurrency": "%s"}
                        """.formatted(type, faceValueJson, dueDate, currency))
                .exchange();
    }

    private void insertManualQuote(String rate, Instant validFrom) {
        http.post()
                .uri("/fx-rates")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"baseCurrency": "USD", "quoteCurrency": "BRL", "rate": "%s", "validFrom": "%s"}
                        """.formatted(rate, SettlementCalendar.format(validFrom)))
                .exchange()
                .expectStatus().isCreated();
    }
}
