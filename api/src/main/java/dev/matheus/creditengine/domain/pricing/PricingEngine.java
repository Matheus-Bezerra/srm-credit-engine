package dev.matheus.creditengine.domain.pricing;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.exception.InvalidPricingInputException;

/**
 * {@code VP = Face / (1 + base + spread)^(dias/30)} (SPEC P4). Arredonda uma vez em BRL; em USD converte o VP já
 * arredondado e arredonda de novo (SPEC P5). Deságio = face − VP arredondado, exato.
 */
public final class PricingEngine {

    private final Map<ReceivableType, PricingStrategy> strategies = new EnumMap<>(ReceivableType.class);
    private final TermConvention termConvention;

    /** Falha aqui, na subida da aplicação, se algum tipo ficar sem strategy ou tiver duas. */
    public PricingEngine(Collection<? extends PricingStrategy> strategies, TermConvention termConvention) {
        this.termConvention = Objects.requireNonNull(termConvention, "termConvention");
        for (PricingStrategy strategy : strategies) {
            if (this.strategies.putIfAbsent(strategy.type(), strategy) != null) {
                throw new IllegalStateException("Mais de uma strategy para " + strategy.type());
            }
        }
        for (ReceivableType type : ReceivableType.values()) {
            if (!this.strategies.containsKey(type)) {
                throw new IllegalStateException("Nenhuma strategy de precificação para " + type);
            }
        }
    }

    /**
     * Prazo entre a liquidação e o vencimento, sem precificar. Permite recusar vencimento vencido (422) antes de
     * buscar câmbio: não faz sentido depender do provedor para dar um erro que não depende dele.
     */
    public Term termBetween(LocalDate settlementDate, LocalDate dueDate) {
        return termConvention.termBetween(settlementDate, dueDate);
    }

    public PricingResult price(PricingRequest request) {
        validate(request);
        PricingStrategy strategy = strategies.get(request.type());
        Term term = termConvention.termBetween(request.settlementDate(), request.dueDate());

        BigDecimal factor = BigDecimal.ONE.add(request.baseRate()).add(strategy.spread());
        BigDecimal rawPresentValue = request.faceValue().amount()
                .divide(DecimalMath.pow(factor, term), MathContext.DECIMAL128);

        Money presentValueBrl = Money.rounded(rawPresentValue, Currency.BRL);
        Money discountBrl = request.faceValue().minus(presentValueBrl);
        Money paidAmount = request.paymentCurrency() == Currency.USD
                ? request.exchangeRate().convert(presentValueBrl)
                : presentValueBrl;

        // O banco recusaria (present_value_brl > 0, paid_amount > 0); melhor um erro claro aqui.
        if (!presentValueBrl.isPositive() || !paidAmount.isPositive()) {
            throw new InvalidPricingInputException("Valor de face pequeno demais: o valor pago arredonda para zero");
        }
        return new PricingResult(term, request.baseRate(), strategy.spread(), presentValueBrl, discountBrl,
                paidAmount, request.exchangeRate());
    }

    private static void validate(PricingRequest request) {
        if (request.faceValue().currency() != Currency.BRL) {
            throw new InvalidPricingInputException("O valor de face deve estar em BRL");
        }
        if (!request.faceValue().isPositive()) {
            throw new InvalidPricingInputException("O valor de face deve ser positivo");
        }
        BigDecimal baseRate = request.baseRate();
        if (baseRate.signum() <= 0 || baseRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new InvalidPricingInputException(
                    "A taxa base deve ser uma fração mensal entre 0 e 1 (ex.: 0.01 = 1% a.m.)");
        }
        ExchangeRate exchangeRate = request.exchangeRate();
        if (request.paymentCurrency() == Currency.BRL && exchangeRate != null) {
            throw new InvalidPricingInputException("Pagamento em BRL não usa cotação de câmbio");
        }
        if (request.paymentCurrency() == Currency.USD
                && (exchangeRate == null || exchangeRate.base() != Currency.USD || exchangeRate.quote() != Currency.BRL)) {
            throw new InvalidPricingInputException("Pagamento em USD exige cotação USD/BRL");
        }
    }
}
