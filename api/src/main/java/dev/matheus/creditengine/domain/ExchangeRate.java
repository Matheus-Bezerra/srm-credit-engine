package dev.matheus.creditengine.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Objects;

/**
 * Cotação de câmbio: {@code rate} unidades de {@code quote} valem 1 unidade de {@code base}
 * (USD→BRL 5.4321 = R$ 5,4321 por dólar), a mesma convenção da tabela {@code fx_rates}.
 */
public record ExchangeRate(Currency base, Currency quote, BigDecimal rate) {

    public ExchangeRate {
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(quote, "quote");
        Objects.requireNonNull(rate, "rate");
        if (base == quote) {
            throw new IllegalArgumentException("Cotação com a mesma moeda nos dois lados: " + base);
        }
        if (rate.signum() <= 0) {
            throw new IllegalArgumentException("Cotação deve ser positiva: " + rate.toPlainString());
        }
    }

    /** Converte um valor na moeda {@code quote} para a moeda {@code base}, arredondando no fim (SPEC P5). */
    public Money convert(Money money) {
        if (money.currency() != quote) {
            throw new IllegalArgumentException(
                    "Cotação " + base + "/" + quote + " não converte valor em " + money.currency());
        }
        return Money.rounded(money.amount().divide(rate, MathContext.DECIMAL128), base);
    }
}
