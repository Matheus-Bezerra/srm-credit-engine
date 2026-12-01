package dev.matheus.creditengine.domain.receivable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;

class ReceivableTest {

    private static final Instant NOW = Instant.parse("2026-01-15T15:00:00Z");
    private static final LocalDate DUE = LocalDate.of(2026, 4, 15);

    @Test
    void registeredReceivableStartsPendingAtVersionZero() {
        Receivable receivable = Receivable.register(UUID.randomUUID(), ReceivableType.DUPLICATA_MERCANTIL,
                new Money(new BigDecimal("100000.00"), Currency.BRL), DUE, NOW);

        assertThat(receivable.status()).isEqualTo(ReceivableStatus.PENDING);
        assertThat(receivable.version()).isZero();
    }

    /** SPEC P13: o título é sempre em BRL; a moeda de pagamento é escolhida só na liquidação. */
    @Test
    void faceValueOutsideBrlIsRejected() {
        assertThatThrownBy(() -> Receivable.register(UUID.randomUUID(), ReceivableType.DUPLICATA_MERCANTIL,
                new Money(new BigDecimal("100.00"), Currency.USD), DUE, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
