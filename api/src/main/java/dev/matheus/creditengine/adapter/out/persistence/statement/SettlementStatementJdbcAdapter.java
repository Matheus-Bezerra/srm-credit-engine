package dev.matheus.creditengine.adapter.out.persistence.statement;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import dev.matheus.creditengine.application.port.out.persistence.SettlementStatementQuery;
import dev.matheus.creditengine.application.shared.PageResult;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.fx.FxQuote;
import dev.matheus.creditengine.domain.fx.FxRateSource;
import dev.matheus.creditengine.domain.settlement.Settlement;
import lombok.RequiredArgsConstructor;

/**
 * Extrato em SQL nativo com {@link JdbcClient}, sem JPA: é só leitura, e o SQL fica visível para conferir o plano
 * de execução contra os índices da V1 ({@code settled_at}, {@code (assignor_id, settled_at)} e
 * {@code (payment_currency, settled_at)}).
 *
 * <p>O {@code WHERE} é montado só com trechos fixos deste arquivo; todo valor vai como parâmetro nomeado, nunca
 * concatenado. Descartado: um SQL único com {@code (:x IS NULL OR coluna = :x)}, que obriga o Postgres a um plano
 * genérico e falha ao inferir o tipo de um parâmetro nulo.
 */
@Repository
@RequiredArgsConstructor
class SettlementStatementJdbcAdapter implements SettlementStatementQuery {

    // O join só traz a origem da cotação (a taxa e a vigência estão no próprio snapshot). O filtro usa apenas colunas
    // de settlements, então o Postgres percorre o índice e junta só as linhas da página.
    private static final String SELECT_PAGE = """
            SELECT s.id, s.receivable_id, s.assignor_id, s.receivable_type, s.face_value, s.payment_currency,
                   s.settlement_date, s.term_days, s.base_rate, s.spread, s.present_value_brl, s.discount_brl,
                   s.paid_amount, s.fx_rate_id, s.fx_rate, s.fx_rate_valid_from, f.source AS fx_rate_source,
                   s.settled_at
              FROM settlements s
              LEFT JOIN fx_rates f ON f.id = s.fx_rate_id""";

    private static final String SELECT_COUNT = "SELECT COUNT(*) FROM settlements s";

    // O id desempata liquidações no mesmo instante; sem ele, a mesma linha poderia aparecer em duas páginas.
    private static final String ORDER_AND_PAGE = " ORDER BY s.settled_at DESC, s.id DESC LIMIT :limit OFFSET :offset";

    private final JdbcClient jdbc;

    /**
     * O total e a página são duas consultas; REPEATABLE READ faz as duas enxergarem o mesmo snapshot, então uma
     * liquidação gravada entre elas não deixa o total diferente das linhas.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<Settlement> find(Filter filter, int page, int size) {
        Map<String, Object> params = new LinkedHashMap<>();
        String where = where(filter, params);

        long total = jdbc.sql(SELECT_COUNT + where).params(params).query(Long.class).single();
        long offset = (long) page * size;
        if (offset >= total) {
            return new PageResult<>(List.of(), page, size, total);
        }

        params.put("limit", size);
        params.put("offset", offset);
        List<Settlement> content = jdbc.sql(SELECT_PAGE + where + ORDER_AND_PAGE).params(params)
                .query(SettlementStatementJdbcAdapter::toSettlement).list();
        return new PageResult<>(content, page, size, total);
    }

    private static String where(Filter filter, Map<String, Object> params) {
        List<String> conditions = new ArrayList<>();
        if (filter.from() != null) {
            conditions.add("s.settled_at >= :from");
            params.put("from", utc(filter.from()));
        }
        if (filter.toExclusive() != null) {
            conditions.add("s.settled_at < :toExclusive");
            params.put("toExclusive", utc(filter.toExclusive()));
        }
        if (filter.assignorId() != null) {
            conditions.add("s.assignor_id = :assignorId");
            params.put("assignorId", filter.assignorId());
        }
        if (filter.currency() != null) {
            // O driver envia o texto como varchar; sem o CAST, o Postgres não compara com o enum nativo.
            conditions.add("s.payment_currency = CAST(:currency AS currency)");
            params.put("currency", filter.currency().name());
        }
        return conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
    }

    /** O driver do Postgres converte {@link OffsetDateTime} para {@code timestamptz}; {@link Instant}, não. */
    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    /** Mesmo mapeamento de {@code SettlementEntity.toDomain}, lido de uma linha de SQL nativo. */
    private static Settlement toSettlement(ResultSet rs, int row) throws SQLException {
        Currency paymentCurrency = Currency.valueOf(rs.getString("payment_currency"));
        UUID fxRateId = rs.getObject("fx_rate_id", UUID.class);
        FxQuote quote = fxRateId == null ? null : new FxQuote(fxRateId,
                new ExchangeRate(Currency.USD, Currency.BRL, rs.getBigDecimal("fx_rate")),
                instant(rs, "fx_rate_valid_from"), FxRateSource.valueOf(rs.getString("fx_rate_source")));
        return new Settlement(
                rs.getObject("id", UUID.class),
                rs.getObject("receivable_id", UUID.class),
                rs.getObject("assignor_id", UUID.class),
                ReceivableType.valueOf(rs.getString("receivable_type")),
                new Money(rs.getBigDecimal("face_value"), Currency.BRL),
                paymentCurrency,
                rs.getObject("settlement_date", LocalDate.class),
                rs.getInt("term_days"),
                rs.getBigDecimal("base_rate"),
                rs.getBigDecimal("spread"),
                new Money(rs.getBigDecimal("present_value_brl"), Currency.BRL),
                new Money(rs.getBigDecimal("discount_brl"), Currency.BRL),
                new Money(rs.getBigDecimal("paid_amount"), paymentCurrency),
                quote,
                instant(rs, "settled_at"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class).toInstant();
    }
}
