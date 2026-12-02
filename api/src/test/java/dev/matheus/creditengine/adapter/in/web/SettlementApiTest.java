package dev.matheus.creditengine.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

import dev.matheus.creditengine.ApiIntegrationTest;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import io.micrometer.core.instrument.MeterRegistry;
import tools.jackson.databind.json.JsonMapper;

/**
 * Liquidação de ponta a ponta contra o Postgres real: golden cases gravados ao centavo, idempotência (SPEC P10) e
 * queda do câmbio sem registro parcial (P8). A concorrência real fica no {@code SettlementConcurrencyTest}.
 */
class SettlementApiTest extends ApiIntegrationTest {

    private static final String ALFA = "a5519000-0000-4000-8000-000000000001";

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Autowired
    private MeterRegistry meters;

    @Test
    void goldenCaseC1IsRecordedToTheCentAndReceivableBecomesSettled() {
        String receivable = registerReceivable("DUPLICATA_MERCANTIL", "100000.00", 90);

        var result = settle(receivable, "BRL", UUID.randomUUID().toString())
                .expectStatus().isCreated()
                .expectHeader().doesNotExist("Idempotent-Replayed")
                .expectBody()
                .jsonPath("$.receivableId").isEqualTo(receivable)
                .jsonPath("$.assignorId").isEqualTo(ALFA)
                .jsonPath("$.settlementDate").isEqualTo("2026-01-15")
                .jsonPath("$.termDays").isEqualTo(90)
                .jsonPath("$.baseRate").isEqualTo("0.01")
                .jsonPath("$.spread").isEqualTo("0.015")
                .jsonPath("$.presentValueBrl").isEqualTo("92859.94")
                .jsonPath("$.discountBrl").isEqualTo("7140.06")
                .jsonPath("$.paidAmount").isEqualTo("92859.94")
                .jsonPath("$.paymentCurrency").isEqualTo("BRL")
                .jsonPath("$.fxRate").doesNotExist()
                .jsonPath("$.settledAt").isEqualTo("2026-01-15T12:00:00")
                .returnResult();
        String id = mapper.readTree(result.getResponseBodyContent()).path("id").asString();

        assertThat(result.getResponseHeaders().getLocation().toString()).endsWith("/settlements/" + id);
        assertThat(receivableStatus(receivable)).isEqualTo("SETTLED");
        assertThat(countRows("settlements")).isEqualTo(1);
        // Pagamento em BRL não depende do câmbio (SPEC P8).
        verify(fxRateProvider, never()).fetchRate(any(), any());
    }

    /** C3, e a consulta devolve a cotação congelada, com a origem lida de fx_rates. */
    @Test
    void goldenCaseC3FreezesTheQuoteUsed() {
        insertManualQuote("5.4321", NOW.minus(Duration.ofHours(1)));
        String receivable = registerReceivable("DUPLICATA_MERCANTIL", "100000.00", 90);

        String id = idOf(settle(receivable, "USD", UUID.randomUUID().toString()).expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.paidAmount").isEqualTo("17094.67")
                .jsonPath("$.paymentCurrency").isEqualTo("USD")
                .jsonPath("$.discountBrl").isEqualTo("7140.06")
                .returnResult().getResponseBodyContent());

        http.get().uri("/settlements/" + id).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.paidAmount").isEqualTo("17094.67")
                .jsonPath("$.fxRate.rate").isEqualTo("5.4321")
                .jsonPath("$.fxRate.validFrom").isEqualTo("2026-01-15T11:00:00")
                .jsonPath("$.fxRate.source").isEqualTo("MANUAL");
    }

    /** Retry de rede ou duplo clique: mesma chave e mesmo pedido devolvem a original, sem gravar outra. */
    @Test
    void sameKeyAndSameRequestReplaysTheOriginalSettlement() {
        String receivable = registerReceivable("CHEQUE_PRE_DATADO", "25000.00", 60);
        String key = UUID.randomUUID().toString();
        String original = idOf(settle(receivable, "BRL", key).expectStatus().isCreated()
                .expectBody().returnResult().getResponseBodyContent());

        settle(receivable, "BRL", key)
                .expectStatus().isOk()
                .expectHeader().valueEquals("Idempotent-Replayed", "true")
                .expectBody()
                .jsonPath("$.id").isEqualTo(original)
                .jsonPath("$.paidAmount").isEqualTo("23337.77");
        assertThat(countRows("settlements")).isEqualTo(1);
    }

    /** O painel de liquidações/min não pode inflar com retry: só a liquidação gravada conta, o replay não. */
    @Test
    void settlementsCounterCountsTheNewSettlementButNotTheReplay() {
        String receivable = registerReceivable("CHEQUE_PRE_DATADO", "25000.00", 60);
        String key = UUID.randomUUID().toString();
        double before = settlementsCount("USD", "CHEQUE_PRE_DATADO");
        insertManualQuote("5.4321", NOW);

        settle(receivable, "USD", key).expectStatus().isCreated();
        assertThat(settlementsCount("USD", "CHEQUE_PRE_DATADO")).isEqualTo(before + 1);

        settle(receivable, "USD", key).expectStatus().isOk();
        assertThat(settlementsCount("USD", "CHEQUE_PRE_DATADO")).isEqualTo(before + 1);
    }

    @Test
    void sameKeyWithDifferentRequestIsUnprocessable() {
        insertManualQuote("5.4321", NOW.minus(Duration.ofHours(1)));
        String receivable = registerReceivable("DUPLICATA_MERCANTIL", "100000.00", 90);
        String key = UUID.randomUUID().toString();
        settle(receivable, "BRL", key).expectStatus().isCreated();

        settle(receivable, "USD", key)
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Chave de idempotência reutilizada");
        assertThat(countRows("settlements")).isEqualTo(1);
    }

    @Test
    void settledReceivableWithAnotherKeyIsConflict() {
        String receivable = registerReceivable("DUPLICATA_MERCANTIL", "100000.00", 90);
        settle(receivable, "BRL", UUID.randomUUID().toString()).expectStatus().isCreated();

        settle(receivable, "BRL", UUID.randomUUID().toString())
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Recebível já liquidado");
        assertThat(countRows("settlements")).isEqualTo(1);
    }

    /**
     * SPEC P8: o câmbio cai e a cotação gravada passou de 4 h. Nada pode ficar gravado pela metade, e como nada foi
     * gravado, o retry com a mesma chave liquida normalmente quando o câmbio volta.
     */
    @Test
    void fxOutageLeavesNoPartialRecordAndTheSameKeyWorksAfterRecovery() {
        insertManualQuote("5.4321", NOW.minus(Duration.ofHours(5)));
        String receivable = registerReceivable("DUPLICATA_MERCANTIL", "100000.00", 90);
        String key = UUID.randomUUID().toString();

        settle(receivable, "USD", key)
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Câmbio indisponível");
        assertThat(countRows("settlements")).isZero();
        assertThat(countRows("idempotency_keys")).isZero();
        assertThat(receivableStatus(receivable)).isEqualTo("PENDING");

        insertManualQuote("5.4321", NOW.minus(Duration.ofMinutes(1)));
        settle(receivable, "USD", key)
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.paidAmount").isEqualTo("17094.67");
    }

    @Test
    void missingIdempotencyKeyIsBadRequest() {
        String receivable = registerReceivable("DUPLICATA_MERCANTIL", "100.00", 30);

        http.post().uri("/settlements").contentType(MediaType.APPLICATION_JSON)
                .body(settleBody(receivable, "BRL")).exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Cabeçalho obrigatório ausente")
                .jsonPath("$.detail").isEqualTo("Informe o cabeçalho Idempotency-Key");
        assertThat(countRows("settlements")).isZero();
    }

    /** Chave fraca como "1" colidiria entre operadores (sem login, a chave é global). */
    @Test
    void idempotencyKeyOutsideUuidFormatIsBadRequest() {
        String receivable = registerReceivable("DUPLICATA_MERCANTIL", "100.00", 30);

        settle(receivable, "BRL", "1")
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.detail").isEqualTo("O valor informado para o parâmetro 'Idempotency-Key' tem formato inválido");
    }

    @Test
    void unknownReceivableIsNotFound() {
        settle(UUID.randomUUID().toString(), "BRL", UUID.randomUUID().toString())
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Recebível não encontrado");
    }

    @Test
    void unknownSettlementIsNotFound() {
        http.get().uri("/settlements/" + UUID.randomUUID()).exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Liquidação não encontrada");
    }

    private ResponseSpec settle(String receivableId, String currency, String key) {
        return http.post().uri("/settlements")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", key)
                .body(settleBody(receivableId, currency))
                .exchange();
    }

    private static String settleBody(String receivableId, String currency) {
        return """
                {"receivableId": "%s", "paymentCurrency": "%s"}""".formatted(receivableId, currency);
    }

    private String registerReceivable(String type, String faceValue, int daysToDue) {
        return idOf(http.post().uri("/receivables")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"assignorId": "%s", "receivableType": "%s", "faceValue": "%s", "dueDate": "%s"}"""
                        .formatted(ALFA, type, faceValue, TODAY.plusDays(daysToDue)))
                .exchange()
                .expectStatus().isCreated()
                .expectBody().returnResult().getResponseBodyContent());
    }

    private String idOf(byte[] body) {
        return mapper.readTree(body).path("id").asString();
    }

    private void insertManualQuote(String rate, Instant validFrom) {
        http.post().uri("/fx-rates")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"baseCurrency": "USD", "quoteCurrency": "BRL", "rate": "%s", "validFrom": "%s"}
                        """.formatted(rate, SettlementCalendar.format(validFrom)))
                .exchange()
                .expectStatus().isCreated();
    }

    private double settlementsCount(String currency, String type) {
        return meters.counter("settlements_total", "currency", currency, "type", type).count();
    }

    private String receivableStatus(String id) {
        return jdbc.sql("SELECT status::text FROM receivables WHERE id = :id")
                .param("id", UUID.fromString(id)).query(String.class).single();
    }

    // Nome de tabela fixo do próprio teste, nunca entrada externa.
    private long countRows(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }
}
