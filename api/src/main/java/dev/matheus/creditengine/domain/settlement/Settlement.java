package dev.matheus.creditengine.domain.settlement;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.fx.FxQuote;
import dev.matheus.creditengine.domain.pricing.PricingResult;
import dev.matheus.creditengine.domain.receivable.Receivable;

/**
 * Registro imutável da liquidação (SPEC P6, P12): uma cópia de tudo que entrou no cálculo, para a auditoria se
 * bastar sem recalcular e sem depender de o título, a taxa base ou a cotação mudarem depois.
 *
 * @param settlementDate data (São Paulo) a partir da qual o prazo foi contado
 * @param fxQuote        cotação congelada no instante da liquidação; {@code null} em pagamento em BRL
 */
public record Settlement(UUID id,
                         UUID receivableId,
                         UUID assignorId,
                         ReceivableType receivableType,
                         Money faceValue,
                         Currency paymentCurrency,
                         LocalDate settlementDate,
                         int termDays,
                         BigDecimal baseRate,
                         BigDecimal spread,
                         Money presentValueBrl,
                         Money discountBrl,
                         Money paidAmount,
                         FxQuote fxQuote,
                         Instant settledAt) {

    public Settlement {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(receivableId, "receivableId");
        Objects.requireNonNull(paymentCurrency, "paymentCurrency");
        Objects.requireNonNull(paidAmount, "paidAmount");
        Objects.requireNonNull(settledAt, "settledAt");
        if (paidAmount.currency() != paymentCurrency) {
            throw new IllegalArgumentException("Valor pago em " + paidAmount.currency() + ", pagamento em "
                    + paymentCurrency);
        }
        // Mesma regra do CHECK ck_settlements_fx_matches_currency: falhar aqui dá um erro claro antes do banco.
        if ((paymentCurrency == Currency.USD) != (fxQuote != null)) {
            throw new IllegalArgumentException("Pagamento em USD exige a cotação usada, e em BRL não leva cotação");
        }
    }

    public static Settlement of(Receivable receivable, PricingResult pricing, LocalDate settlementDate,
                                FxQuote fxQuote, Instant settledAt) {
        return new Settlement(UUID.randomUUID(), receivable.id(), receivable.assignorId(), receivable.type(),
                receivable.faceValue(), pricing.paidAmount().currency(), settlementDate, pricing.term().days(),
                pricing.baseRate(), pricing.spread(), pricing.presentValueBrl(), pricing.discountBrl(),
                pricing.paidAmount(), fxQuote, settledAt);
    }
}
