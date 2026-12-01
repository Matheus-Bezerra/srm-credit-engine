package dev.matheus.creditengine.application.service.pricing;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;

import dev.matheus.creditengine.application.shared.Instants;
import dev.matheus.creditengine.application.port.out.persistence.BaseRateRepository;
import dev.matheus.creditengine.application.service.fx.FxRateService;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.fx.FxQuote;
import dev.matheus.creditengine.domain.pricing.PricingEngine;
import dev.matheus.creditengine.domain.pricing.PricingRequest;
import dev.matheus.creditengine.domain.pricing.PricingResult;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;

/**
 * Calcula quanto o cedente receberia se o título fosse liquidado agora, com as mesmas entradas que a liquidação
 * usaria: data de hoje, taxa base vigente e, em USD, a cotação vigente. Não grava nada além da cotação publicada
 * pelo provedor.
 */
@Service
@RequiredArgsConstructor
public class SimulationService {

    private final PricingEngine pricingEngine;
    private final BaseRateRepository baseRateRepository;
    private final FxRateService fxRateService;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    public Simulation simulate(SimulationCommand command) {
        LocalDate settlementDate = SettlementCalendar.today(clock);
        // Vencimento vencido é 422 com ou sem câmbio; checar antes evita um 503 enganoso com o provedor fora.
        pricingEngine.termBetween(settlementDate, command.dueDate());

        BigDecimal baseRate = baseRateRepository.findCurrent(Instants.now(clock))
                .orElseThrow(() -> new IllegalStateException("Nenhuma taxa base vigente cadastrada"));
        FxQuote fxQuote = command.paymentCurrency() == Currency.USD
                ? fxRateService.currentRate(Currency.USD, Currency.BRL)
                : null;

        PricingResult result = Timer.builder("pricing_duration")
                .description("Tempo do motor de precificação")
                .publishPercentileHistogram()
                .register(meterRegistry)
                .record(() -> pricingEngine.price(new PricingRequest(
                        command.type(),
                        command.faceValue(),
                        settlementDate,
                        command.dueDate(),
                        baseRate,
                        command.paymentCurrency(),
                        fxQuote == null ? null : fxQuote.rate())));
        return new Simulation(settlementDate, result, fxQuote);
    }
}
