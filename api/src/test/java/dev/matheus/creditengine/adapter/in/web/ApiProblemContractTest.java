package dev.matheus.creditengine.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.matheus.creditengine.ApiIntegrationTest;
import dev.matheus.creditengine.adapter.in.web.dto.error.ApiProblem;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Impede o Swagger de divergir da API nos erros. Dois elos: (1) o que a API devolve de verdade tem só os campos
 * do {@link ApiProblem}; (2) cada exemplo documentado tem esses mesmos campos e o status da resposta onde aparece.
 */
class ApiProblemContractTest extends ApiIntegrationTest {

    private static final Set<String> FIELDS = Arrays.stream(ApiProblem.class.getRecordComponents())
            .map(c -> c.getName()).collect(Collectors.toSet());
    private static final Set<String> REQUIRED = Set.of("title", "status", "detail");
    private static final Set<String> FIELD_PROBLEM = Set.of("field", "messages");
    private static final String PROBLEM_JSON = "application/problem+json";

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void realErrorResponsesUseOnlyTheDocumentedFields() throws Exception {
        List<String> bodies = new ArrayList<>();
        bodies.add(post("/pricing/simulations", "{}", 400));
        bodies.add(post("/pricing/simulations", "{ não é json", 400));
        bodies.add(post("/pricing/simulations", """
                {"receivableType": "DUPLICATA_MERCANTIL", "faceValue": "100.00", "dueDate": "%s",
                 "paymentCurrency": "BRL"}""".formatted(TODAY), 422));
        bodies.add(post("/pricing/simulations", """
                {"receivableType": "DUPLICATA_MERCANTIL", "faceValue": "100.00", "dueDate": "%s",
                 "paymentCurrency": "USD"}""".formatted(TODAY.plusDays(30)), 503));
        String quote = """
                {"baseCurrency": "USD", "quoteCurrency": "BRL", "rate": "5.4321", "validFrom": "2026-01-15T11:30:00"}""";
        post("/fx-rates", quote, 201);
        bodies.add(post("/fx-rates", quote, 409));
        bodies.add(post("/receivables", """
                {"assignorId": "%s", "receivableType": "CHEQUE_PRE_DATADO", "faceValue": "100.00",
                 "dueDate": "%s"}""".formatted(UUID.randomUUID(), TODAY.plusDays(30)), 422));
        bodies.add(get("/receivables/" + UUID.randomUUID(), 404));
        bodies.add(get("/receivables?size=0", 400));
        bodies.add(post("/settlements", """
                {"receivableId": "%s", "paymentCurrency": "BRL"}""".formatted(UUID.randomUUID()), 400));
        bodies.add(get("/settlements/" + UUID.randomUUID(), 404));
        bodies.add(get("/settlements?from=2026-02-01&to=2026-01-31", 400));
        bodies.add(http.post().uri("/settlements/batch").contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString()).body("{\"settlements\": []}").exchange()
                .expectStatus().isBadRequest().returnResult(String.class).getResponseBody());

        for (String body : bodies) {
            assertDocumentedShape(mapper.readTree(body));
        }
    }

    @Test
    void everyDocumentedErrorExampleMatchesTheContractAndItsStatus() throws Exception {
        String api = http.get().uri("/v3/api-docs").exchange().expectStatus().isOk()
                .returnResult(String.class).getResponseBody();

        int examples = 0;
        for (Map.Entry<String, JsonNode> path : mapper.readTree(api).path("paths").properties()) {
            for (Map.Entry<String, JsonNode> operation : path.getValue().properties()) {
                for (Map.Entry<String, JsonNode> response : operation.getValue().path("responses").properties()) {
                    JsonNode problem = response.getValue().path("content").path(PROBLEM_JSON);
                    if (problem.isMissingNode()) {
                        continue;
                    }
                    assertThat(problem.path("schema").path("$ref").asString())
                            .as("%s %s %s", operation.getKey(), path.getKey(), response.getKey())
                            .endsWith("/ApiProblem");
                    for (Map.Entry<String, JsonNode> example : problem.path("examples").properties()) {
                        JsonNode value = example.getValue().path("value");
                        JsonNode body = value.isString() ? mapper.readTree(value.asString()) : value;

                        assertDocumentedShape(body);
                        assertThat(body.path("status").asInt())
                                .as("exemplo '%s' em %s %s", example.getKey(), path.getKey(), response.getKey())
                                .isEqualTo(Integer.parseInt(response.getKey()));
                        examples++;
                    }
                }
            }
        }
        // Sem este piso o teste passaria vazio se os exemplos sumissem do Swagger.
        assertThat(examples).isGreaterThanOrEqualTo(7);
    }

    private String get(String uri, int expectedStatus) {
        return http.get().uri(uri).exchange()
                .expectStatus().isEqualTo(expectedStatus)
                .returnResult(String.class).getResponseBody();
    }

    private String post(String uri, String json, int expectedStatus) {
        return http.post().uri(uri).contentType(MediaType.APPLICATION_JSON).body(json).exchange()
                .expectStatus().isEqualTo(expectedStatus)
                .returnResult(String.class).getResponseBody();
    }

    private static void assertDocumentedShape(JsonNode body) {
        Set<String> keys = body.properties().stream().map(Map.Entry::getKey).collect(Collectors.toSet());
        assertThat(keys).as("campos de %s", body).isSubsetOf(FIELDS).containsAll(REQUIRED);
        for (JsonNode error : body.path("errors")) {
            Set<String> errorKeys = error.properties().stream().map(Map.Entry::getKey).collect(Collectors.toSet());
            assertThat(errorKeys).as("campos de um item de errors em %s", body).isEqualTo(FIELD_PROBLEM);
        }
    }
}
