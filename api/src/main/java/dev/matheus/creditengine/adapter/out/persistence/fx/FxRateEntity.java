package dev.matheus.creditengine.adapter.out.persistence.fx;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.fx.FxRateSource;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Só leitura pela JPA: a gravação é um INSERT ... ON CONFLICT nativo (ver {@link FxRateJpaRepository}). */
@Entity
@Table(name = "fx_rates")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class FxRateEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "base_currency", nullable = false)
    private Currency baseCurrency;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "quote_currency", nullable = false)
    private Currency quoteCurrency;

    @Column(nullable = false, precision = 18, scale = 8)
    private BigDecimal rate;

    @Column(name = "valid_from", nullable = false)
    private Instant validFrom;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private FxRateSource source;
}
