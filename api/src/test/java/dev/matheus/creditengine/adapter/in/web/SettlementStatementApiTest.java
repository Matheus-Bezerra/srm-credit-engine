package dev.matheus.creditengine.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient.BodyContentSpec;

import dev.matheus.creditengine.ApiIntegrationTest;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Extrato de ponta a ponta, contra o Postgres real. As liquidações entram por INSERT direto (o trigger da V3 só
 * barra UPDATE e DELETE), porque o extrato depende do instante da liquidação, e pela API ele seria sempre o do
 * relógio fixo dos testes.
 */
class SettlementStatementApiTest extends ApiIntegrationTest {

    private static final UUID ALFA = UUID.fromString("a5519000-0000-4000-8000-000000000001");
    private static final UUID BETA = UUID.fromString("a5519000-0000-4000-8000-000000000002");

    private final JsonMapper mapper = JsonMapper.builder().build();

    /**
     * 23:30 em Brasília do dia 14 já é dia 15 em UTC. O filtro é por data de Brasília, então essa liquidação é do
     * dia 14, e as duas pontas do período entram.
     */
    @Test
    void periodIsInclusiveOnBothEndsInBrasiliaDates() {
        UUID beforeStart = settleBrl(ALFA, "2026-01-10T02:59:59Z"); // 09/01 23:59:59 em SP
        UUID firstInstant = settleBrl(ALFA, "2026-01-10T03:00:00Z"); // 10/01 00:00 em SP
        UUID lateOnLastDay = settleBrl(ALFA, "2026-01-15T02:30:00Z"); // 14/01 23:30 em SP
        UUID nextDay = settleBrl(ALFA, "2026-01-15T03:00:00Z"); // 15/01 00:00 em SP

        assertThat(ids("/settlements?from=2026-01-10&to=2026-01-14")).containsExactly(lateOnLastDay, firstInstant);
        assertThat(ids("/settlements?from=2026-01-15")).containsExactly(nextDay);
        assertThat(ids("/settlements?to=2026-01-09")).containsExactly(beforeStart);
        assertThat(ids("/settlements?from=2026-01-14&to=2026-01-14")).containsExactly(lateOnLastDay);
    }

    @Test
    void filtersByAssignor() {
        UUID alfa = settleBrl(ALFA, "2026-01-10T15:00:00Z");
        settleBrl(BETA, "2026-01-11T15:00:00Z");

        assertThat(ids("/settlements?assignorId=" + ALFA)).containsExactly(alfa);
        assertThat(ids("/settlements?assignorId=" + UUID.randomUUID())).isEmpty();
    }

    /** O filtro compara com o enum nativo do Postgres; sem o CAST no SQL, esta consulta falharia com 500. */
    @Test
    void filtersByPaymentCurrency() {
        UUID brl = settleBrl(ALFA, "2026-01-10T15:00:00Z");
        UUID usd = settleUsd(ALFA, "2026-01-11T15:00:00Z");

        assertThat(ids("/settlements?currency=USD")).containsExactly(usd);
        assertThat(ids("/settlements?currency=BRL")).containsExactly(brl);
    }

    @Test
    void combinedFiltersArePagedNewestFirstWithStableOrder() {
        String sameInstant = "2026-01-12T15:00:00Z";
        UUID a = settleBrl(ALFA, sameInstant);
        UUID b = settleBrl(ALFA, sameInstant);
        UUID older = settleBrl(ALFA, "2026-01-11T15:00:00Z");
        settleUsd(ALFA, "2026-01-13T15:00:00Z"); // outra moeda
        settleBrl(BETA, "2026-01-12T16:00:00Z"); // outro cedente
        settleBrl(ALFA, "2026-01-20T15:00:00Z"); // fora do período

        String query = "/settlements?from=2026-01-01&to=2026-01-15&assignorId=" + ALFA + "&currency=BRL&size=2";
        // No empate de instante, o id maior vem primeiro: a ordem não muda entre uma página e outra.
        List<UUID> tied = compareLikePostgres(a, b) > 0 ? List.of(a, b) : List.of(b, a);

        get(query).jsonPath("$.totalElements").isEqualTo(3).jsonPath("$.totalPages").isEqualTo(2);
        assertThat(ids(query)).containsExactlyElementsOf(tied);
        assertThat(ids(query + "&page=1")).containsExactly(older);
        get(query + "&page=2").jsonPath("$.content.length()").isEqualTo(0).jsonPath("$.totalElements").isEqualTo(3);
    }

    @Test
    void entriesHaveTheSameShapeAsTheSettlementLookup() {
        UUID usd = settleUsd(ALFA, "2026-01-11T15:00:00Z");
        UUID brl = settleBrl(BETA, "2026-01-10T15:00:00Z");

        get("/settlements")
                .jsonPath("$.content[0].id").isEqualTo(usd.toString())
                .jsonPath("$.content[0].assignorId").isEqualTo(ALFA.toString())
                .jsonPath("$.content[0].receivableType").isEqualTo("DUPLICATA_MERCANTIL")
                .jsonPath("$.content[0].faceValue").isEqualTo("100000.00")
                .jsonPath("$.content[0].presentValueBrl").isEqualTo("92859.94")
                .jsonPath("$.content[0].discountBrl").isEqualTo("7140.06")
                .jsonPath("$.content[0].paidAmount").isEqualTo("17094.67")
                .jsonPath("$.content[0].paymentCurrency").isEqualTo("USD")
                .jsonPath("$.content[0].baseRate").isEqualTo("0.01")
                .jsonPath("$.content[0].spread").isEqualTo("0.015")
                .jsonPath("$.content[0].fxRate.rate").isEqualTo("5.4321")
                .jsonPath("$.content[0].fxRate.source").isEqualTo("MANUAL")
                .jsonPath("$.content[0].fxRate.validFrom").isEqualTo("2026-01-11T11:00:00")
                .jsonPath("$.content[0].termDays").isEqualTo(90)
                .jsonPath("$.content[0].settlementDate").isEqualTo("2026-01-11")
                .jsonPath("$.content[0].settledAt").isEqualTo("2026-01-11T12:00:00")
                .jsonPath("$.content[1].id").isEqualTo(brl.toString())
                .jsonPath("$.content[1].paidAmount").isEqualTo("92859.94")
                .jsonPath("$.content[1].fxRate").doesNotExist();
    }

    @Test
    void invertedPeriodIsBadRequestPointingToThePeriod() {
        badRequest("/settlements?from=2026-02-01&to=2026-01-31", "period",
                "a data final (to) deve ser igual ou posterior à inicial (from)");
    }

    @Test
    void malformedFiltersAreBadRequestPointingToTheField() {
        badRequest("/settlements?currency=EUR", "currency", "tem valor ou formato inválido");
        badRequest("/settlements?from=01/02/2026", "from", "tem valor ou formato inválido");
        badRequest("/settlements?assignorId=alfa", "assignorId", "tem valor ou formato inválido");
        badRequest("/settlements?size=101", "size", "deve estar entre 1 e 100");
    }

    private void badRequest(String uri, String field, String message) {
        http.get().uri(uri).exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo(field)
                .jsonPath("$.errors[0].messages[0]").isEqualTo(message);
    }

    private BodyContentSpec get(String uri) {
        return http.get().uri(uri).exchange().expectStatus().isOk().expectBody();
    }

    private List<UUID> ids(String uri) {
        byte[] body = http.get().uri(uri).exchange().expectStatus().isOk()
                .expectBody().returnResult().getResponseBodyContent();
        JsonNode content = mapper.readTree(body).path("content");
        return content.valueStream().map(node -> UUID.fromString(node.path("id").asString())).toList();
    }

    /** Golden case C1: duplicata de R$ 100.000 em 90 dias, paga em BRL. */
    private UUID settleBrl(UUID assignor, String settledAt) {
        return insertSettlement(assignor, Instant.parse(settledAt), "BRL", "92859.94", null);
    }

    /** Golden case C3: o mesmo título pago em USD a 5,4321, com cotação manual vigente desde 1 h antes. */
    private UUID settleUsd(UUID assignor, String settledAt) {
        Instant at = Instant.parse(settledAt);
        UUID fxRateId = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO fx_rates (id, base_currency, quote_currency, rate, valid_from, source)
                VALUES (:id, 'USD', 'BRL', 5.4321, :validFrom, 'MANUAL')""")
                .param("id", fxRateId)
                .param("validFrom", utc(at.minusSeconds(3600)))
                .update();
        return insertSettlement(assignor, at, "USD", "17094.67", fxRateId);
    }

    private UUID insertSettlement(UUID assignor, Instant settledAt, String currency, String paidAmount,
                                  UUID fxRateId) {
        UUID receivableId = UUID.randomUUID();
        UUID settlementId = UUID.randomUUID();
        LocalDate settlementDate = SettlementCalendar.local(settledAt).toLocalDate();
        jdbc.sql("""
                INSERT INTO receivables (id, assignor_id, type, face_value, due_date, status)
                VALUES (:id, :assignor, 'DUPLICATA_MERCANTIL', 100000.00, :dueDate, 'SETTLED')""")
                .param("id", receivableId)
                .param("assignor", assignor)
                .param("dueDate", settlementDate.plusDays(90))
                .update();
        jdbc.sql("""
                INSERT INTO settlements (id, receivable_id, assignor_id, receivable_type, face_value,
                    payment_currency, settlement_date, term_days, base_rate, spread, present_value_brl,
                    discount_brl, paid_amount, fx_rate_id, fx_rate, fx_rate_valid_from, settled_at)
                SELECT :id, :receivableId, :assignor, 'DUPLICATA_MERCANTIL', 100000.00,
                       CAST(:currency AS currency), :settlementDate, 90, 0.01, 0.015, 92859.94,
                       7140.06, CAST(:paidAmount AS NUMERIC), f.id, f.rate, f.valid_from, :settledAt
                  FROM (SELECT 1) one
                  LEFT JOIN fx_rates f ON f.id = :fxRateId""")
                .param("id", settlementId)
                .param("receivableId", receivableId)
                .param("assignor", assignor)
                .param("currency", currency)
                .param("settlementDate", settlementDate)
                .param("paidAmount", paidAmount)
                .param("fxRateId", fxRateId, Types.OTHER)
                .param("settledAt", utc(settledAt))
                .update();
        return settlementId;
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    /**
     * O Postgres ordena o uuid byte a byte, sem sinal. {@code UUID.compareTo} usa long com sinal e inverte a ordem
     * quando os ids diferem no bit mais alto, o que tornava este teste instável (ids são aleatórios).
     */
    private static int compareLikePostgres(UUID x, UUID y) {
        int high = Long.compareUnsigned(x.getMostSignificantBits(), y.getMostSignificantBits());
        return high != 0 ? high : Long.compareUnsigned(x.getLeastSignificantBits(), y.getLeastSignificantBits());
    }
}
