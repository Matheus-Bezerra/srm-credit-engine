package dev.matheus.creditengine.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import dev.matheus.creditengine.ApiIntegrationTest;
import tools.jackson.databind.json.JsonMapper;

/**
 * Concorrência de verdade (SPEC P10, P11): requisições HTTP em threads paralelas contra o Postgres real, não chamadas
 * em sequência. Em todos os casos o banco termina com exatamente uma liquidação para o recebível.
 *
 * <p>Os dois primeiros testes disparam as threads juntas e conferem o resultado, seja qual for a ordem em que o banco
 * as atendeu. O terceiro força a sobreposição: segura o lock da linha até as duas requisições estarem esperando.
 */
class SettlementConcurrencyTest extends ApiIntegrationTest {

    private static final String ALFA = "a5519000-0000-4000-8000-000000000001";
    private static final int THREADS = 8;
    private static final Duration WAIT_LIMIT = Duration.ofSeconds(15);

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Autowired
    private DataSource dataSource;

    /** Operadores diferentes liquidando o mesmo título ao mesmo tempo: um grava, os outros recebem 409. */
    @Test
    void concurrentSettlementsWithDifferentKeysRecordExactlyOne() throws Exception {
        String receivable = registerReceivable();
        List<String> keys = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            keys.add(UUID.randomUUID().toString());
        }

        List<Response> responses = settleConcurrently(receivable, keys);

        assertThat(responses).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(responses).filteredOn(r -> r.status() == 409).hasSize(THREADS - 1);
        assertThat(settlementsOf(receivable)).isEqualTo(1);
    }

    /** Duplo clique (ou retry agressivo) com a mesma chave: um cria, os outros recebem a mesma liquidação. */
    @Test
    void concurrentSettlementsWithSameKeyReturnTheSameSettlement() throws Exception {
        String receivable = registerReceivable();
        String key = UUID.randomUUID().toString();

        List<Response> responses = settleConcurrently(receivable, List.of(key, key, key, key, key, key, key, key));

        assertThat(responses).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(responses).filteredOn(r -> r.status() == 200).hasSize(THREADS - 1)
                .allMatch(Response::replayed);
        assertThat(responses).extracting(Response::settlementId).containsOnly(responses.getFirst().settlementId());
        assertThat(settlementsOf(receivable)).isEqualTo(1);
    }

    /**
     * "A primeira ainda não terminou": o teste trava a linha do recebível, dispara A e B com a mesma chave e só solta
     * quando o Postgres mostra as duas esperando o lock. Uma grava; a outra, liberada só depois do commit da primeira,
     * relê a chave e devolve a mesma liquidação. Prova que o conflito sempre espera a outra transação terminar.
     */
    @Test
    void secondRequestWaitingForTheFirstReturnsItsSettlement() throws Exception {
        String receivable = registerReceivable();
        String key = UUID.randomUUID().toString();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try (Connection lock = dataSource.getConnection()) {
            lock.setAutoCommit(false);
            try (PreparedStatement select = lock.prepareStatement(
                    "SELECT id FROM receivables WHERE id = ? FOR UPDATE")) {
                select.setObject(1, UUID.fromString(receivable));
                select.executeQuery();
            }

            Future<Response> first = pool.submit(() -> settle(receivable, key));
            Future<Response> second = pool.submit(() -> settle(receivable, key));
            awaitSessionsWaitingForLock(2);
            assertThat(first.isDone()).as("A não pode responder enquanto a linha está travada").isFalse();
            assertThat(second.isDone()).as("B não pode responder enquanto a linha está travada").isFalse();

            lock.commit();

            List<Response> responses = List.of(first.get(WAIT_LIMIT.toSeconds(), TimeUnit.SECONDS),
                    second.get(WAIT_LIMIT.toSeconds(), TimeUnit.SECONDS));
            assertThat(responses).extracting(Response::status).containsExactlyInAnyOrder(201, 200);
            assertThat(responses).extracting(Response::settlementId)
                    .containsOnly(responses.getFirst().settlementId());
            assertThat(settlementsOf(receivable)).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    /** Todas as threads esperam a largada e disparam juntas, para maximizar a sobreposição. */
    private List<Response> settleConcurrently(String receivable, List<String> keys) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(keys.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Response>> futures = new ArrayList<>();
            for (String key : keys) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return settle(receivable, key);
                }));
            }
            start.countDown();
            List<Response> responses = new ArrayList<>();
            for (Future<Response> future : futures) {
                responses.add(future.get(WAIT_LIMIT.toSeconds(), TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            pool.shutdownNow();
        }
    }

    private Response settle(String receivable, String key) {
        var result = http.post().uri("/settlements")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", key)
                .body("""
                        {"receivableId": "%s", "paymentCurrency": "BRL"}""".formatted(receivable))
                .exchange()
                .returnResult(String.class);
        int status = result.getStatus().value();
        String id = status < 300 ? mapper.readTree(result.getResponseBody()).path("id").asString() : null;
        return new Response(status, id, "true".equals(result.getResponseHeaders().getFirst("Idempotent-Replayed")));
    }

    /**
     * Espera, sem sleep fixo, até o Postgres mostrar as sessões bloqueadas esperando lock. Só conta sessões deste
     * banco, então nada de fora do teste interfere.
     */
    private void awaitSessionsWaitingForLock(int expected) throws InterruptedException {
        Instant deadline = Instant.now().plus(WAIT_LIMIT);
        while (Instant.now().isBefore(deadline)) {
            long waiting = jdbc.sql("""
                    SELECT count(*) FROM pg_stat_activity
                    WHERE datname = current_database() AND wait_event_type = 'Lock'
                    """).query(Long.class).single();
            if (waiting >= expected) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("As requisições não chegaram a esperar o lock em " + WAIT_LIMIT);
    }

    private String registerReceivable() {
        var result = http.post().uri("/receivables")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"assignorId": "%s", "receivableType": "DUPLICATA_MERCANTIL", "faceValue": "100000.00",
                         "dueDate": "%s"}""".formatted(ALFA, TODAY.plusDays(90)))
                .exchange()
                .expectStatus().isCreated()
                .returnResult(String.class);
        return mapper.readTree(result.getResponseBody()).path("id").asString();
    }

    private long settlementsOf(String receivable) {
        return jdbc.sql("SELECT count(*) FROM settlements WHERE receivable_id = :id")
                .param("id", UUID.fromString(receivable)).query(Long.class).single();
    }

    private record Response(int status, String settlementId, boolean replayed) {
    }
}
