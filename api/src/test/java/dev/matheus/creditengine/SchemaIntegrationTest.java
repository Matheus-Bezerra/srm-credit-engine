package dev.matheus.creditengine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.fx.FxRateSource;
import dev.matheus.creditengine.domain.receivable.ReceivableStatus;

/**
 * Sobe a aplicação inteira contra um Postgres real: prova que as migrações aplicam, que o Hibernate
 * aceita o esquema (ddl-auto=validate) e que as regras gravadas no banco se sustentam sozinhas.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
// @SpringBootTest não liga exportadores de métricas por padrão; sem isto /actuator/prometheus responde 404.
@AutoConfigureMetrics
@TestPropertySource(properties = "fx.scheduler.enabled=false")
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

	/** SPEC P12: a liquidação gravada não muda nem some, nem por SQL direto. */
	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = {
			"UPDATE settlements SET paid_amount = 1.00 WHERE id = :id",
			"DELETE FROM settlements WHERE id = :id",
			"UPDATE idempotency_keys SET request_hash = repeat('0', 64) WHERE settlement_id = :id",
			"DELETE FROM idempotency_keys WHERE settlement_id = :id" })
	void settlementAndItsIdempotencyKeyAreAppendOnly(String statement) {
		UUID settlement = insertSettlement(insertReceivable(), "BRL", null, null, null);
		insertIdempotencyKey(settlement);

		assertThatThrownBy(() -> jdbc.sql(statement).param("id", settlement).update())
			.hasMessageContaining("só aceita inclusão");
		assertThat(jdbc.sql("SELECT paid_amount FROM settlements WHERE id = :id")
			.param("id", settlement)
			.query(BigDecimal.class)
			.single()).isEqualByComparingTo("92859.94");
	}

	/** TRUNCATE não dispara trigger de linha: precisa do seu próprio. */
	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "TRUNCATE settlements CASCADE", "TRUNCATE idempotency_keys" })
	void appendOnlyTablesCannotBeTruncated(String statement) {
		insertIdempotencyKey(insertSettlement(insertReceivable(), "BRL", null, null, null));

		assertThatThrownBy(() -> jdbc.sql(statement).update()).hasMessageContaining("só aceita inclusão");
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

	/**
	 * Cada enum do domínio existe duas vezes: no Java e como tipo nativo do Postgres. Se alguém mudar um lado
	 * (ex.: ALTER TYPE currency ADD VALUE 'EUR') e esquecer o outro, este teste quebra no CI, não em produção.
	 * O nome do tipo vem de uma lista fixa do teste, nunca de entrada externa; tipo não pode ser parâmetro em SQL.
	 */
	@ParameterizedTest(name = "{0}")
	@MethodSource("javaEnumsMirroredInDatabase")
	void javaEnumMatchesPostgresEnum(String postgresType, Class<? extends Enum<?>> javaEnum) {
		List<String> databaseValues = jdbc.sql("SELECT unnest(enum_range(NULL::" + postgresType + "))::text")
			.query(String.class)
			.list();

		assertThat(databaseValues).containsExactlyInAnyOrder(
				Arrays.stream(javaEnum.getEnumConstants()).map(Enum::name).toArray(String[]::new));
	}

	static Stream<Arguments> javaEnumsMirroredInDatabase() {
		return Stream.of(
				Arguments.of("currency", Currency.class),
				Arguments.of("receivable_type", ReceivableType.class),
				Arguments.of("fx_rate_source", FxRateSource.class),
				Arguments.of("receivable_status", ReceivableStatus.class));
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

	private void insertIdempotencyKey(UUID settlement) {
		jdbc.sql("""
				INSERT INTO idempotency_keys (idempotency_key, request_hash, settlement_id)
				VALUES (:key, repeat('a', 64), :settlement)
				""")
			.param("key", UUID.randomUUID().toString())
			.param("settlement", settlement)
			.update();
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
	private UUID insertSettlement(UUID receivable, String currency, UUID fxRateId, BigDecimal fxRate,
			OffsetDateTime fxValidFrom) {
		UUID id = UUID.randomUUID();
		jdbc.sql("""
				INSERT INTO settlements (id, receivable_id, assignor_id, receivable_type, face_value, payment_currency,
				    settlement_date, term_days, base_rate, spread, present_value_brl, discount_brl, paid_amount,
				    fx_rate_id, fx_rate, fx_rate_valid_from)
				VALUES (:id, :receivable, :assignor, 'DUPLICATA_MERCANTIL', 100000.00, CAST(:currency AS currency),
				    :today, 90, 0.01, 0.015, 92859.94, 7140.06, :paid,
				    :fxRateId, :fxRate, :fxValidFrom)
				""")
			.param("id", id)
			.param("receivable", receivable)
			.param("assignor", ALFA)
			.param("currency", currency)
			.param("today", LocalDate.now())
			.param("paid", "USD".equals(currency) ? new BigDecimal("17094.67") : new BigDecimal("92859.94"))
			.param("fxRateId", fxRateId)
			.param("fxRate", fxRate)
			.param("fxValidFrom", fxValidFrom)
			.update();
		return id;
	}

}
