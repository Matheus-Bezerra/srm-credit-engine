package dev.matheus.creditengine.adapter.in.web.dto.fx;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import dev.matheus.creditengine.domain.Currency;
import io.swagger.v3.oas.annotations.media.Schema;

/** Cotação como string pelo mesmo motivo do valor de face; o formato espelha {@code NUMERIC(18,8)}. */
@Schema(description = "Cotação informada pelo operador")
public record ManualFxRateRequest(
        @Schema(example = "USD") @NotNull(message = "é obrigatória") Currency baseCurrency,
        @Schema(example = "BRL") @NotNull(message = "é obrigatória") Currency quoteCurrency,

        @Schema(description = "Unidades de quoteCurrency por 1 baseCurrency, até 8 casas", example = "5.4321")
        @NotNull(message = "é obrigatória")
        @Pattern(regexp = "^\\d{1,10}(\\.\\d{1,8})?$",
                message = "deve ser um valor decimal com até 10 dígitos inteiros e 8 casas, ponto como separador")
        @DecimalMin(value = "0", inclusive = false, message = "deve ser maior que zero")
        String rate,

        // lenient = false: sem isto o Jackson descarta o "Z" de "2026-01-15T14:30:00Z" em silêncio e a cotação
        // entraria 3 horas errada. Com o campo estrito, um horário com offset é recusado com 400.
        @Schema(description = "Início da vigência, no horário de Brasília (ISO-8601, sem offset). Omitido = agora; "
                + "não pode estar no futuro", example = "2026-01-15T09:00:00", nullable = true)
        @JsonFormat(lenient = OptBoolean.FALSE)
        LocalDateTime validFrom) {
}
