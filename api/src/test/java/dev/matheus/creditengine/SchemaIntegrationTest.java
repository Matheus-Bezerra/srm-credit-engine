package dev.matheus.creditengine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Sobe a aplicação inteira contra um Postgres real: prova que as migrações aplicam, que o Hibernate
 * aceita o esquema (ddl-auto=validate) e que as regras gravadas no banco se sustentam sozinhas.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
// @SpringBootTest não liga exportadores de métricas por padrão; sem isto /actuator/prometheus responde 404.
@AutoConfigureMetrics
class SchemaIntegrationTest {

	private static final UUID ALFA = UUID.fromString("a5519000-0000-4000-8000-000000000001");

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private RestTestClient http;

	@Test
	void flywayCreatesAllTables() {
		var tables = jdbc.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'")
			.query(String.class)
			.list();

		assertThat(tables).contains("assignors", "base_rates", "fx_rates", "receivables", "settlements",
				"idempotency_keys", "flyway_schema_history");
	}

	@Test
	void seedProvidesBaseRateOfOnePercentAndThreeAssignors() {
		BigDecimal baseRate = jdbc.sql("SELECT rate FROM base_rates WHERE valid_from <= now() ORDER BY valid_from DESC LIMIT 1")
			.query(BigDecimal.class)
			.single();
		Integer assignors = jdbc.sql("SELECT count(*) FROM assignors").query(Integer.class).single();

		assertThat(baseRate).isEqualByComparingTo("0.01");
		assertThat(assignors).isEqualTo(3);
	}

	@Test
	void usdSettlementWithoutFxRateIsRejected() {
		UUID receivable = insertReceivable();

		assertThatThrownBy(() -> insertSettlement(receivable, "USD", null, null, null))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_settlements_fx_matches_currency");
	}

	@Test
	void brlSettlementCarryingFxRateIsRejected() {
		UUID receivable = insertReceivable();
		OffsetDateTime validFrom = OffsetDateTime.now(ZoneOffset.UTC);
		UUID fxRate = insertFxRate(validFrom);

		assertThatThrownBy(() -> insertSettlement(receivable, "BRL", fxRate, new BigDecimal("5.4321"), validFrom))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_settlements_fx_matches_currency");
	}

	@Test
	void fxRateWithUnsupportedCurrencyIsRejected() {
		assertThatThrownBy(() -> jdbc.sql("""
				INSERT INTO fx_rates (id, base_currency, quote_currency, rate, valid_from, source)
				VALUES (:id, 'EUR', 'BRL', 6.2000, now(), 'MANUAL')
				""")
			.param("id", UUID.randomUUID())
			.update())
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("invalid input value for enum currency");
	}

	@Test
	void prometheusEndpointIsExposed() {
		String body = http.get()
			.uri("/actuator/prometheus")
			.exchange()
			.expectStatus()
			.isOk()
			.returnResult(String.class)
			.getResponseBody();

		assertThat(body).contains("jvm_memory_used_bytes");
	}

	private UUID insertReceivable() {
		UUID id = UUID.randomUUID();
		jdbc.sql("""
				INSERT INTO receivables (id, assignor_id, type, face_value, due_date, status)
				VALUES (:id, :assignor, 'DUPLICATA_MERCANTIL', 100000.00, :due, 'PENDING')
				""")
			.param("id", id)
			.param("assignor", ALFA)
			.param("due", LocalDate.now().plusDays(90))
			.update();
		return id;
	}

	private UUID insertFxRate(OffsetDateTime validFrom) {
		UUID id = UUID.randomUUID();
		jdbc.sql("""
				INSERT INTO fx_rates (id, base_currency, quote_currency, rate, valid_from, source)
				VALUES (:id, 'USD', 'BRL', 5.4321, :validFrom, 'MANUAL')
				""")
			.param("id", id)
			.param("validFrom", validFrom)
			.update();
		return id;
	}

	// Valores do golden case C1 (BRL) / C3 (USD); só a combinação moeda x câmbio varia entre os testes.
	private void insertSettlement(UUID receivable, String currency, UUID fxRateId, BigDecimal fxRate,
			OffsetDateTime fxValidFrom) {
		jdbc.sql("""
				INSERT INTO settlements (id, receivable_id, assignor_id, receivable_type, face_value, payment_currency,
				    settlement_date, term_days, base_rate, spread, present_value_brl, discount_brl, paid_amount,
				    fx_rate_id, fx_rate, fx_rate_valid_from)
				VALUES (:id, :receivable, :assignor, 'DUPLICATA_MERCANTIL', 100000.00, CAST(:currency AS currency),
				    :today, 90, 0.01, 0.015, 92859.94, 7140.06, :paid,
				    :fxRateId, :fxRate, :fxValidFrom)
				""")
			.param("id", UUID.randomUUID())
			.param("receivable", receivable)
			.param("assignor", ALFA)
			.param("currency", currency)
			.param("today", LocalDate.now())
			.param("paid", "USD".equals(currency) ? new BigDecimal("17094.67") : new BigDecimal("92859.94"))
			.param("fxRateId", fxRateId)
			.param("fxRate", fxRate)
			.param("fxValidFrom", fxValidFrom)
			.update();
	}

}
