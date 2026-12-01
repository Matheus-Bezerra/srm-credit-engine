package dev.matheus.creditengine.adapter.out.persistence.baserate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Só leitura: a taxa base vem do seed (SPEC P2); não há endpoint para alterá-la nesta versão. */
@Entity
@Table(name = "base_rates")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class BaseRateEntity {

    @Id
    private UUID id;

    @Column(nullable = false, precision = 12, scale = 8)
    private BigDecimal rate;

    @Column(name = "valid_from", nullable = false)
    private Instant validFrom;
}
