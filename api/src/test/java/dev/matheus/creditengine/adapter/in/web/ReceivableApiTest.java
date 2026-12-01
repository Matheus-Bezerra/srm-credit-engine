package dev.matheus.creditengine.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

import dev.matheus.creditengine.ApiIntegrationTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Cadastro e consulta de recebíveis de ponta a ponta, contra o Postgres real e o seed de cedentes. */
class ReceivableApiTest extends ApiIntegrationTest {

    private static final String ALFA = "a5519000-0000-4000-8000-000000000001";

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void registeredReceivableIsPendingAndReachableThroughLocation() {
        var result = register(ALFA, "\"100000.00\"", TODAY.plusDays(90).toString())
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.status").isEqualTo("PENDING")
                .jsonPath("$.faceValue").isEqualTo("100000.00")
                .jsonPath("$.dueDate").isEqualTo("2026-04-15")
                .jsonPath("$.createdAt").isEqualTo("2026-01-15T12:00:00")
                .returnResult();
        String location = result.getResponseHeaders().getLocation().toString();
        String id = mapper.readTree(result.getResponseBodyContent()).path("id").asString();

        assertThat(location).endsWith("/receivables/" + id);
        http.get().uri(location).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(id)
                .jsonPath("$.assignorId").isEqualTo(ALFA)
                .jsonPath("$.receivableType").isEqualTo("DUPLICATA_MERCANTIL");
    }

    @Test
    void unknownAssignorIsUnprocessable() {
        register(UUID.randomUUID().toString(), "\"100.00\"", TODAY.plusDays(30).toString())
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Cedente inexistente");
        assertThat(countReceivables()).isZero();
    }

    /** A liquidação é em D+0: um título que vence hoje nunca poderia ser liquidado. */
    @Test
    void dueDateTodayIsUnprocessable() {
        register(ALFA, "\"100.00\"", TODAY.toString())
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Prazo inválido");
    }

    @Test
    void zeroFaceValueIsBadRequestPointingToTheField() {
        register(ALFA, "\"0\"", TODAY.plusDays(30).toString())
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("faceValue")
                .jsonPath("$.errors[0].messages[0]").isEqualTo("deve ser maior que zero");
    }

    @Test
    void unknownReceivableIsNotFound() {
        http.get().uri("/receivables/" + UUID.randomUUID()).exchange()
                .expectStatus().isNotFound()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Recebível não encontrado");
    }

    @Test
    void pendingFilterHidesSettledAndPaginatesNewestFirst() {
        String older = idOf(register(ALFA, "\"100.00\"", TODAY.plusDays(30).toString()));
        String newer = idOf(register(ALFA, "\"200.00\"", TODAY.plusDays(30).toString()));
        // O relógio dos testes é fixo: sem isto os dois teriam o mesmo createdAt e a ordem cairia no desempate por id.
        jdbc.sql("UPDATE receivables SET created_at = created_at - interval '1 hour' WHERE id = :id")
                .param("id", UUID.fromString(older)).update();
        markSettled(idOf(register(ALFA, "\"300.00\"", TODAY.plusDays(30).toString())));

        http.get().uri("/receivables?status=PENDING&size=1").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(2)
                .jsonPath("$.totalPages").isEqualTo(2)
                .jsonPath("$.content.length()").isEqualTo(1)
                .jsonPath("$.content[0].id").isEqualTo(newer);
        http.get().uri("/receivables?status=PENDING&size=1&page=1").exchange()
                .expectBody()
                .jsonPath("$.content[0].id").isEqualTo(older);
        http.get().uri("/receivables").exchange()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(3);
    }

    @Test
    void pageSizeAboveLimitIsBadRequestPointingToTheField() {
        http.get().uri("/receivables?size=101").exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("size")
                .jsonPath("$.errors[0].messages[0]").isEqualTo("deve estar entre 1 e 100");
    }

    @Test
    void unknownStatusIsBadRequestPointingToTheField() {
        http.get().uri("/receivables?status=PAGO").exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("status")
                .jsonPath("$.errors[0].messages[0]").isEqualTo("tem valor ou formato inválido");
    }

    private ResponseSpec register(String assignorId, String faceValueJson, String dueDate) {
        return http.post().uri("/receivables")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"assignorId": "%s", "receivableType": "DUPLICATA_MERCANTIL", "faceValue": %s,
                         "dueDate": "%s"}""".formatted(assignorId, faceValueJson, dueDate))
                .exchange();
    }

    private String idOf(ResponseSpec response) {
        JsonNode body = mapper.readTree(response.expectStatus().isCreated()
                .returnResult(String.class).getResponseBody());
        return body.path("id").asString();
    }

    // A liquidação entra no próximo commit; aqui basta o status gravado para provar o filtro.
    private void markSettled(String id) {
        jdbc.sql("UPDATE receivables SET status = 'SETTLED' WHERE id = :id")
                .param("id", UUID.fromString(id)).update();
    }

    private long countReceivables() {
        return jdbc.sql("SELECT count(*) FROM receivables").query(Long.class).single();
    }
}
