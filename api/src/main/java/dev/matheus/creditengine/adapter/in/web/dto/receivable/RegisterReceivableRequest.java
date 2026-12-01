package dev.matheus.creditengine.adapter.in.web.dto.receivable;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import dev.matheus.creditengine.adapter.in.web.format.Decimals;
import dev.matheus.creditengine.domain.ReceivableType;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Título a cadastrar; fica pendente até ser liquidado")
public record RegisterReceivableRequest(
        @Schema(description = "Cedente dono do título (ver GET /assignors)",
                example = "a5519000-0000-4000-8000-000000000001")
        @NotNull(message = "é obrigatório")
        UUID assignorId,

        @Schema(description = "Tipo do recebível; define o spread", example = "DUPLICATA_MERCANTIL")
        @NotNull(message = "é obrigatório")
        ReceivableType receivableType,

        @Schema(description = "Valor de face em BRL, string decimal com até 2 casas", example = "100000.00")
        @NotNull(message = "é obrigatório")
        @Pattern(regexp = Decimals.MONEY_PATTERN, message = Decimals.MONEY_PATTERN_MESSAGE)
        @DecimalMin(value = "0.01", message = "deve ser maior que zero")
        String faceValue,

        @Schema(description = "Data de vencimento (ISO-8601); deve ser posterior a hoje", example = "2026-12-30")
        @NotNull(message = "é obrigatória")
        LocalDate dueDate) {
}
