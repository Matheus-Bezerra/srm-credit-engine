package dev.matheus.creditengine.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

import dev.matheus.creditengine.ApiIntegrationTest;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lote liquidado item a item (SPEC P9): cada item tem sua transação e seu status, e reenviar o lote é idempotente
 * item a item.
 */
class BatchSettlementApiTest extends ApiIntegrationTest {

    private static final String ALFA = "a5519000-0000-4000-8000-000000000001";

    private final JsonMapper mapper = JsonMapper.builder().build();

    /**
     * Um item bom, um já liquidado, um inexistente e um em USD sem cotação: só o bom é gravado, e cada recusado traz
     * o mesmo status e título que teria numa liquidação unitária.
     */
    @Test
    void mixedBatchSettlesTheGoodItemAndReportsEachFailure() {
        String good = registerReceivable();
        String alreadySettled = registerReceivable();
        settleOne(alreadySettled);
        String unknown = UUID.randomUUID().toString();
        String withoutFx = registerReceivable();

        settleBatch(UUID.randomUUID().toString(), item(good, "BRL"), item(alreadySettled, "BRL"),
                item(unknown, "BRL"), item(withoutFx, "USD"))
                .expectStatus().isEqualTo(207)
                .expectBody()
                .jsonPath("$.succeeded").isEqualTo(1)
                .jsonPath("$.failed").isEqualTo(3)
                .jsonPath("$.results[0].receivableId").isEqualTo(good)
                .jsonPath("$.results[0].status").isEqualTo(201)
                .jsonPath("$.results[0].settlement.paidAmount").isEqualTo("92859.94")
                .jsonPath("$.results[0].problem").doesNotExist()
                .jsonPath("$.results[1].status").isEqualTo(409)
                .jsonPath("$.results[1].problem.title").isEqualTo("Recebível já liquidado")
                .jsonPath("$.results[1].settlement").doesNotExist()
                .jsonPath("$.results[2].status").isEqualTo(404)
                .jsonPath("$.results[3].status").isEqualTo(503)
                .jsonPath("$.results[3].problem.title").isEqualTo("Câmbio indisponível");

        assertThat(status(good)).isEqualTo("SETTLED");
        assertThat(status(withoutFx)).isEqualTo("PENDING");
        assertThat(countSettlements()).isEqualTo(2);
    }

    /** Retry do lote inteiro (timeout no cliente, por exemplo): nada é liquidado de novo. */
    @Test
    void resendingTheSameBatchReplaysEachItem() {
        String first = registerReceivable();
        String second = registerReceivable();
        String key = UUID.randomUUID().toString();
        byte[] original = settleBatch(key, item(first, "BRL"), item(second, "BRL"))
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.results[0].status").isEqualTo(201)
                .jsonPath("$.results[1].status").isEqualTo(201)
                .returnResult().getResponseBodyContent();

        settleBatch(key, item(first, "BRL"), item(second, "BRL"))
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.results[0].status").isEqualTo(200)
                .jsonPath("$.results[0].settlement.id").isEqualTo(settlementId(original, 0))
                .jsonPath("$.results[1].status").isEqualTo(200)
                .jsonPath("$.results[1].settlement.id").isEqualTo(settlementId(original, 1));
        assertThat(countSettlements()).isEqualTo(2);
    }

    @Test
    void repeatedReceivableRejectsTheWholeBatchBeforeSettlingAnything() {
        String receivable = registerReceivable();
        String other = registerReceivable();

        settleBatch(UUID.randomUUID().toString(), item(other, "BRL"), item(receivable, "BRL"),
                item(receivable, "USD"))
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Lote inválido");
        assertThat(countSettlements()).isZero();
    }

    @Test
    void emptyBatchIsBadRequest() {
        settleBatch(UUID.randomUUID().toString())
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Lote inválido");
    }

    private ResponseSpec settleBatch(String key, String... items) {
        return http.post().uri("/settlements/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", key)
                .body("{\"settlements\": [" + String.join(", ", items) + "]}")
                .exchange();
    }

    private static String item(String receivableId, String currency) {
        return """
                {"receivableId": "%s", "paymentCurrency": "%s"}""".formatted(receivableId, currency);
    }

    private void settleOne(String receivable) {
        http.post().uri("/settlements")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .body(item(receivable, "BRL"))
                .exchange()
                .expectStatus().isCreated();
    }

    private String registerReceivable() {
        byte[] body = http.post().uri("/receivables")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"assignorId": "%s", "receivableType": "DUPLICATA_MERCANTIL", "faceValue": "100000.00",
                         "dueDate": "%s"}""".formatted(ALFA, TODAY.plusDays(90)))
                .exchange()
                .expectStatus().isCreated()
                .expectBody().returnResult().getResponseBodyContent();
        return mapper.readTree(body).path("id").asString();
    }

    private String settlementId(byte[] batchBody, int index) {
        return mapper.readTree(batchBody).path("results").path(index).path("settlement").path("id").asString();
    }

    private String status(String receivable) {
        return jdbc.sql("SELECT status::text FROM receivables WHERE id = :id")
                .param("id", UUID.fromString(receivable)).query(String.class).single();
    }

    private long countSettlements() {
        return jdbc.sql("SELECT count(*) FROM settlements").query(Long.class).single();
    }
}
