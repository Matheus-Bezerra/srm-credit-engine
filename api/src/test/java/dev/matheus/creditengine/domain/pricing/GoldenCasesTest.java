package dev.matheus.creditengine.domain.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;

/**
 * Golden cases da seção 4.3 do enunciado. Os valores esperados vêm do enunciado, nunca de um cálculo
 * nosso. Prazo em meses inteiros = múltiplos de 30 dias na convenção dias corridos / 30 (SPEC P1).
 */
class GoldenCasesTest {

    private static final LocalDate SETTLEMENT_DATE = LocalDate.of(2026, 1, 15);
    private static final BigDecimal BASE_RATE = new BigDecimal("0.01");

    private final PricingEngine engine = new PricingEngine(
            List.of(new DuplicataMercantilPricingStrategy(), new ChequePreDatadoPricingStrategy()),
            TermConvention.ACTUAL_OVER_30);

    @ParameterizedTest(name = "{0}")
    @CsvSource(nullValues = "-", value = {
            // caso, tipo,              face,      meses, moeda, câmbio, pago esperado, VP BRL,   deságio BRL
            "C1, DUPLICATA_MERCANTIL, 100000.00, 3,     BRL,   -,      92859.94,      92859.94, 7140.06",
            "C2, CHEQUE_PRE_DATADO,   25000.00,  2,     BRL,   -,      23337.77,      23337.77, 1662.23",
            "C3, DUPLICATA_MERCANTIL, 100000.00, 3,     USD,   5.4321, 17094.67,      92859.94, 7140.06"
    })
    void reproducesGoldenCaseToTheCent(String id, ReceivableType type, String face, int months, Currency paymentCurrency,
                                       String fxRate, String expectedPaid, String expectedPvBrl, String expectedDiscount) {
        ExchangeRate exchangeRate = fxRate == null ? null
                : new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal(fxRate));

        PricingResult result = engine.price(new PricingRequest(
                type,
                new Money(new BigDecimal(face), Currency.BRL),
                SETTLEMENT_DATE,
                SETTLEMENT_DATE.plusDays(months * 30L),
                BASE_RATE,
                paymentCurrency,
                exchangeRate));

        assertThat(result.paidAmount()).isEqualTo(new Money(new BigDecimal(expectedPaid), paymentCurrency));
        assertThat(result.presentValueBrl()).isEqualTo(new Money(new BigDecimal(expectedPvBrl), Currency.BRL));
        assertThat(result.discountBrl()).isEqualTo(new Money(new BigDecimal(expectedDiscount), Currency.BRL));
    }
}
