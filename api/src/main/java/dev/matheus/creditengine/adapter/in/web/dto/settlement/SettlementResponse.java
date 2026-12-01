package dev.matheus.creditengine.adapter.in.web.dto.settlement;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import dev.matheus.creditengine.adapter.in.web.dto.fx.FxRateResponse;
import dev.matheus.creditengine.adapter.in.web.format.Decimals;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import dev.matheus.creditengine.domain.settlement.Settlement;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Liquidação registrada: cópia imutável de tudo que entrou no cálculo")
public record SettlementResponse(
        UUID id,
        UUID receivableId,
        UUID assignorId,
        @Schema(example = "DUPLICATA_MERCANTIL") ReceivableType receivableType,
        @Schema(description = "Valor de face em BRL", example = "100000.00") String faceValue,
        @Schema(example = "BRL") Currency paymentCurrency,
        @Schema(description = "Data da liquidação (America/Sao_Paulo), início do prazo") LocalDate settlementDate,
        @Schema(description = "Prazo em dias corridos até o vencimento", example = "90") int termDays,
        @Schema(description = "Taxa base mensal usada", example = "0.01") String baseRate,
        @Schema(description = "Spread mensal usado", example = "0.015") String spread,
        @Schema(description = "Valor presente em BRL", example = "92859.94") String presentValueBrl,
        @Schema(description = "Deságio em BRL (face − valor presente)", example = "7140.06") String discountBrl,
        @Schema(description = "Valor pago ao cedente, na moeda de pagamento", example = "92859.94") String paidAmount,
        @Schema(description = "Cotação congelada na liquidação; null em pagamento em BRL", nullable = true)
        FxRateResponse fxRate,
        @Schema(description = "Instante da liquidação, no horário de Brasília (ISO-8601, sem offset)",
                example = "2026-11-30T22:23:07") LocalDateTime settledAt) {

    public static SettlementResponse from(Settlement settlement) {
        return new SettlementResponse(
                settlement.id(),
                settlement.receivableId(),
                settlement.assignorId(),
                settlement.receivableType(),
                Decimals.money(settlement.faceValue()),
                settlement.paymentCurrency(),
                settlement.settlementDate(),
                settlement.termDays(),
                Decimals.rate(settlement.baseRate()),
                Decimals.rate(settlement.spread()),
                Decimals.money(settlement.presentValueBrl()),
                Decimals.money(settlement.discountBrl()),
                Decimals.money(settlement.paidAmount()),
                settlement.fxQuote() == null ? null : FxRateResponse.from(settlement.fxQuote()),
                SettlementCalendar.local(settlement.settledAt()));
    }
}
