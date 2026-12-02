package dev.matheus.creditengine.adapter.in.web.dto.pricing;

import java.time.LocalDate;

import dev.matheus.creditengine.application.service.pricing.PricingOutcome;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.pricing.PricingResult;
import dev.matheus.creditengine.adapter.in.web.dto.fx.FxRateResponse;
import dev.matheus.creditengine.adapter.in.web.format.Decimals;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado da simulação, com tudo o que entrou no cálculo")
public record SimulationResponse(
        @Schema(description = "Data da liquidação considerada (hoje, America/Sao_Paulo)") LocalDate settlementDate,
        @Schema(description = "Prazo em dias corridos até o vencimento", example = "90") int termDays,
        @Schema(description = "Taxa base mensal vigente", example = "0.01") String baseRate,
        @Schema(description = "Spread mensal do tipo de recebível", example = "0.015") String spread,
        @Schema(description = "Valor presente em BRL", example = "92859.94") String presentValueBrl,
        @Schema(description = "Deságio em BRL (face − valor presente)", example = "7140.06") String discountBrl,
        @Schema(description = "Valor pago ao cedente, na moeda de pagamento", example = "92859.94") String paidAmount,
        @Schema(example = "BRL") Currency paymentCurrency,
        @Schema(description = "Cotação usada; null em pagamento em BRL", nullable = true) FxRateResponse fxRate) {

    public static SimulationResponse from(PricingOutcome simulation) {
        PricingResult result = simulation.result();
        return new SimulationResponse(
                simulation.settlementDate(),
                result.term().days(),
                Decimals.rate(result.baseRate()),
                Decimals.rate(result.spread()),
                Decimals.money(result.presentValueBrl()),
                Decimals.money(result.discountBrl()),
                Decimals.money(result.paidAmount()),
                result.paidAmount().currency(),
                simulation.fxQuote() == null ? null : FxRateResponse.from(simulation.fxQuote()));
    }
}
