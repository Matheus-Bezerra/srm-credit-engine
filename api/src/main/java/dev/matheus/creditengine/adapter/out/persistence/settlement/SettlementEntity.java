package dev.matheus.creditengine.adapter.out.persistence.settlement;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Formula;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.fx.FxQuote;
import dev.matheus.creditengine.domain.fx.FxRateSource;
import dev.matheus.creditengine.domain.settlement.Settlement;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * {@code @Immutable}: o Hibernate nunca gera UPDATE para esta entidade, nem por engano de dirty checking. O trigger
 * da V3 garante o mesmo no banco.
 */
@Entity
@Immutable
@Table(name = "settlements")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class SettlementEntity {

    @Id
    private UUID id;

    @Column(name = "receivable_id", nullable = false)
    private UUID receivableId;

    @Column(name = "assignor_id", nullable = false)
    private UUID assignorId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "receivable_type", nullable = false)
    private ReceivableType receivableType;

    @Column(name = "face_value", nullable = false, precision = 19, scale = 2)
    private BigDecimal faceValue;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "payment_currency", nullable = false)
    private Currency paymentCurrency;

    @Column(name = "settlement_date", nullable = false)
    private LocalDate settlementDate;

    @Column(name = "term_days", nullable = false)
    private int termDays;

    @Column(name = "base_rate", nullable = false, precision = 12, scale = 8)
    private BigDecimal baseRate;

    @Column(nullable = false, precision = 12, scale = 8)
    private BigDecimal spread;

    @Column(name = "present_value_brl", nullable = false, precision = 19, scale = 2)
    private BigDecimal presentValueBrl;

    @Column(name = "discount_brl", nullable = false, precision = 19, scale = 2)
    private BigDecimal discountBrl;

    @Column(name = "paid_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal paidAmount;

    @Column(name = "fx_rate_id")
    private UUID fxRateId;

    @Column(name = "fx_rate", precision = 18, scale = 8)
    private BigDecimal fxRate;

    @Column(name = "fx_rate_valid_from")
    private Instant fxRateValidFrom;

    /**
     * Origem da cotação (mock ou manual), lida de {@code fx_rates} na consulta. Não é copiada para a liquidação:
     * a cotação gravada nunca muda, então o id basta para encontrá-la.
     */
    @Formula("(SELECT f.source FROM fx_rates f WHERE f.id = fx_rate_id)")
    private String fxRateSource;

    @Column(name = "settled_at", nullable = false)
    private Instant settledAt;

    static SettlementEntity from(Settlement settlement) {
        SettlementEntity entity = new SettlementEntity();
        entity.id = settlement.id();
        entity.receivableId = settlement.receivableId();
        entity.assignorId = settlement.assignorId();
        entity.receivableType = settlement.receivableType();
        entity.faceValue = settlement.faceValue().amount();
        entity.paymentCurrency = settlement.paymentCurrency();
        entity.settlementDate = settlement.settlementDate();
        entity.termDays = settlement.termDays();
        entity.baseRate = settlement.baseRate();
        entity.spread = settlement.spread();
        entity.presentValueBrl = settlement.presentValueBrl().amount();
        entity.discountBrl = settlement.discountBrl().amount();
        entity.paidAmount = settlement.paidAmount().amount();
        FxQuote quote = settlement.fxQuote();
        if (quote != null) {
            entity.fxRateId = quote.id();
            entity.fxRate = quote.rate().rate();
            entity.fxRateValidFrom = quote.validFrom();
        }
        entity.settledAt = settlement.settledAt();
        return entity;
    }

    Settlement toDomain() {
        // Taxa e vigência vêm da própria linha (o snapshot); só a origem vem de fx_rates.
        FxQuote quote = fxRateId == null ? null : new FxQuote(fxRateId,
                new ExchangeRate(Currency.USD, Currency.BRL, fxRate), fxRateValidFrom,
                FxRateSource.valueOf(fxRateSource));
        return new Settlement(id, receivableId, assignorId, receivableType, new Money(faceValue, Currency.BRL),
                paymentCurrency, settlementDate, termDays, baseRate, spread, new Money(presentValueBrl, Currency.BRL),
                new Money(discountBrl, Currency.BRL), new Money(paidAmount, paymentCurrency), quote, settledAt);
    }
}
