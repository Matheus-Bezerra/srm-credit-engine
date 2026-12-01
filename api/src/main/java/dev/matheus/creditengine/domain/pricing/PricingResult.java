package dev.matheus.creditengine.domain.pricing;

import java.math.BigDecimal;

import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.Money;

/**
 * Resultado do cálculo com tudo que entrou nele. Os campos correspondem às colunas de {@code settlements}, para a
 * liquidação gravar o snapshot auditável sem recalcular.
 *
 * @param paidAmount    valor pago ao cedente, na moeda de pagamento
 * @param exchangeRate  cotação usada; {@code null} em pagamento em BRL
 */
public record PricingResult(Term term,
                            BigDecimal baseRate,
                            BigDecimal spread,
                            Money presentValueBrl,
                            Money discountBrl,
                            Money paidAmount,
                            ExchangeRate exchangeRate) {
}
