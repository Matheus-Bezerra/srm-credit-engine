package dev.matheus.creditengine.adapter.in.web.dto.fx;

import java.time.LocalDateTime;
import java.util.UUID;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.fx.FxQuote;
import dev.matheus.creditengine.domain.fx.FxRateSource;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import dev.matheus.creditengine.adapter.in.web.format.Decimals;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cotação de câmbio: quantas unidades de quoteCurrency valem 1 baseCurrency")
public record FxRateResponse(
        UUID id,
        @Schema(example = "USD") Currency baseCurrency,
        @Schema(example = "BRL") Currency quoteCurrency,
        @Schema(description = "Reais por dólar, string decimal", example = "5.4321") String rate,
        @Schema(description = "Início da vigência, no horário de Brasília (ISO-8601, sem offset)",
                example = "2026-11-30T22:23:07") LocalDateTime validFrom,
        @Schema(description = "Origem da cotação") FxRateSource source) {

    public static FxRateResponse from(FxQuote quote) {
        return new FxRateResponse(quote.id(), quote.rate().base(), quote.rate().quote(),
                Decimals.rate(quote.rate().rate()), SettlementCalendar.local(quote.validFrom()), quote.source());
    }
}
