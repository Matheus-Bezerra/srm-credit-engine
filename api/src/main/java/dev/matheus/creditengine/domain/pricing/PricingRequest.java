package dev.matheus.creditengine.domain.pricing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;

/**
 * Entrada do motor. A taxa base e o câmbio chegam prontos: quem os escolhe (vigência, provedor) é a aplicação,
 * e o motor continua determinístico e testável sem banco nem relógio.
 *
 * @param exchangeRate cotação USD→BRL quando o pagamento é em USD; {@code null} em BRL
 */
public record PricingRequest(ReceivableType type,
                             Money faceValue,
                             LocalDate settlementDate,
                             LocalDate dueDate,
                             BigDecimal baseRate,
                             Currency paymentCurrency,
                             ExchangeRate exchangeRate) {

    public PricingRequest {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(faceValue, "faceValue");
        Objects.requireNonNull(settlementDate, "settlementDate");
        Objects.requireNonNull(dueDate, "dueDate");
        Objects.requireNonNull(baseRate, "baseRate");
        Objects.requireNonNull(paymentCurrency, "paymentCurrency");
    }
}
