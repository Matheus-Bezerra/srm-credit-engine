package dev.matheus.creditengine.adapter.in.web.dto.receivable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import dev.matheus.creditengine.adapter.in.web.format.Decimals;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import dev.matheus.creditengine.domain.receivable.Receivable;
import dev.matheus.creditengine.domain.receivable.ReceivableStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Título cadastrado")
public record ReceivableResponse(
        UUID id,
        UUID assignorId,
        @Schema(example = "DUPLICATA_MERCANTIL") ReceivableType receivableType,
        @Schema(description = "Valor de face em BRL", example = "100000.00") String faceValue,
        @Schema(example = "2026-12-30") LocalDate dueDate,
        @Schema(example = "PENDING") ReceivableStatus status,
        @Schema(description = "Cadastro, no horário de Brasília (ISO-8601, sem offset)",
                example = "2026-11-30T22:23:07") LocalDateTime createdAt) {

    public static ReceivableResponse from(Receivable receivable) {
        return new ReceivableResponse(receivable.id(), receivable.assignorId(), receivable.type(),
                Decimals.money(receivable.faceValue()), receivable.dueDate(), receivable.status(),
                SettlementCalendar.local(receivable.createdAt()));
    }
}
