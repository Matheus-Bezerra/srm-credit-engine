package dev.matheus.creditengine.domain.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.exception.InvalidPricingInputException;
import dev.matheus.creditengine.domain.exception.NonPositiveTermException;

class PricingEngineTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 1, 15);
    private static final BigDecimal BASE_RATE = new BigDecimal("0.01");
    private static final Money FACE = brl("100000.00");
    private static final ExchangeRate USD_BRL = new ExchangeRate(Currency.USD, Currency.BRL, new BigDecimal("5.4321"));

    private final PricingEngine engine = new PricingEngine(
            List.of(new DuplicataMercantilPricingStrategy(), new ChequePreDatadoPricingStrategy()),
            TermConvention.ACTUAL_OVER_30);

    // Bordas do SPEC §4. 1 e 31 dias vêm do SPEC; 45 dias (1,5 mês) exercita o caminho exp/ln.
    @ParameterizedTest(name = "{0} dias -> {1}")
    @CsvSource({"1, 99917.73", "31, 97480.71", "45, 96363.86"})
    void pricesNonIntegerTermsWithCalendarDaysOver30(int days, String expectedPv) {
        PricingResult result = engine.price(duplicataBrl(FACE, TODAY.plusDays(days)));

        assertThat(result.term().days()).isEqualTo(days);
        assertThat(result.presentValueBrl()).isEqualTo(brl(expectedPv));
        assertThat(result.discountBrl()).isEqualTo(FACE.minus(brl(expectedPv)));
    }

    @Test
    void recordsTheRatesItUsedForAudit() {
        PricingResult result = engine.price(request(ReceivableType.CHEQUE_PRE_DATADO, FACE, TODAY.plusDays(60),
                Currency.BRL, null));

        assertThat(result.baseRate()).isEqualByComparingTo("0.01");
        assertThat(result.spread()).isEqualByComparingTo("0.025");
        assertThat(result.exchangeRate()).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsDueDateOnOrBeforeSettlementDate(int days) {
        assertThatThrownBy(() -> engine.price(duplicataBrl(FACE, TODAY.plusDays(days))))
                .isInstanceOf(NonPositiveTermException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "-100.00"})
    void rejectsNonPositiveFaceValue(String face) {
        assertThatThrownBy(() -> engine.price(duplicataBrl(brl(face), TODAY.plusDays(30))))
                .isInstanceOf(InvalidPricingInputException.class);
    }

    @Test
    void rejectsFaceValueOutsideBrl() {
        Money usdFace = new Money(new BigDecimal("100.00"), Currency.USD);

        assertThatThrownBy(() -> engine.price(duplicataBrl(usdFace, TODAY.plusDays(30))))
                .isInstanceOf(InvalidPricingInputException.class);
    }

    // Taxa é fração ao mês: "1" (100% a.m.) quase certamente é alguém digitando 1% como inteiro.
    @ParameterizedTest
    @ValueSource(strings = {"0", "-0.01", "1"})
    void rejectsBaseRateOutsideOpenUnitInterval(String baseRate) {
        PricingRequest request = new PricingRequest(ReceivableType.DUPLICATA_MERCANTIL, FACE, TODAY,
                TODAY.plusDays(30), new BigDecimal(baseRate), Currency.BRL, null);

        assertThatThrownBy(() -> engine.price(request)).isInstanceOf(InvalidPricingInputException.class);
    }

    @Test
    void requiresUsdToBrlRateOnlyForUsdPayment() {
        ExchangeRate inverted = new ExchangeRate(Currency.BRL, Currency.USD, new BigDecimal("0.18"));

        assertThatThrownBy(() -> engine.price(request(ReceivableType.DUPLICATA_MERCANTIL, FACE, TODAY.plusDays(30),
                Currency.USD, null))).isInstanceOf(InvalidPricingInputException.class);
        assertThatThrownBy(() -> engine.price(request(ReceivableType.DUPLICATA_MERCANTIL, FACE, TODAY.plusDays(30),
                Currency.USD, inverted))).isInstanceOf(InvalidPricingInputException.class);
        assertThatThrownBy(() -> engine.price(request(ReceivableType.DUPLICATA_MERCANTIL, FACE, TODAY.plusDays(30),
                Currency.BRL, USD_BRL))).isInstanceOf(InvalidPricingInputException.class);
    }

    // R$ 0,01 vira US$ 0,0018, que arredonda para zero: o banco recusaria (paid_amount > 0), então o motor recusa antes.
    @Test
    void rejectsPaymentThatRoundsToZero() {
        assertThatThrownBy(() -> engine.price(request(ReceivableType.DUPLICATA_MERCANTIL, brl("0.01"),
                TODAY.plusDays(1), Currency.USD, USD_BRL))).isInstanceOf(InvalidPricingInputException.class);
    }

    @Test
    void failsAtConstructionWhenAReceivableTypeHasNoStrategy() {
        assertThatThrownBy(() -> new PricingEngine(List.of(new DuplicataMercantilPricingStrategy()),
                TermConvention.ACTUAL_OVER_30)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void failsAtConstructionWhenATypeHasTwoStrategies() {
        assertThatThrownBy(() -> new PricingEngine(List.of(new DuplicataMercantilPricingStrategy(),
                new DuplicataMercantilPricingStrategy(), new ChequePreDatadoPricingStrategy()),
                TermConvention.ACTUAL_OVER_30)).isInstanceOf(IllegalStateException.class);
    }

    private static PricingRequest duplicataBrl(Money face, LocalDate dueDate) {
        return request(ReceivableType.DUPLICATA_MERCANTIL, face, dueDate, Currency.BRL, null);
    }

    private static PricingRequest request(ReceivableType type, Money face, LocalDate dueDate,
                                          Currency paymentCurrency, ExchangeRate exchangeRate) {
        return new PricingRequest(type, face, TODAY, dueDate, BASE_RATE, paymentCurrency, exchangeRate);
    }

    private static Money brl(String amount) {
        return new Money(new BigDecimal(amount), Currency.BRL);
    }
}
