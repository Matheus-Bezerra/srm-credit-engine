package dev.matheus.creditengine.adapter.in.web.dto.pricing;

import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ReceivableType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * O valor de face chega como string: um número JSON passaria por {@code double} no cliente JavaScript e poderia
 * perder centavos antes de chegar aqui. O formato espelha {@code NUMERIC(19,2)}.
 */
@Schema(description = "Dados do recebível para simular a liquidação agora")
public record SimulationRequest(
        @Schema(description = "Tipo do recebível; define o spread", example = "DUPLICATA_MERCANTIL")
        @NotNull(message = "é obrigatório")
        ReceivableType receivableType,

        @Schema(description = "Valor de face em BRL, string decimal com até 2 casas", example = "100000.00")
        @NotNull(message = "é obrigatório")
        @Pattern(regexp = "^\\d{1,17}(\\.\\d{1,2})?$",
                message = "deve ser um valor decimal com até 17 dígitos inteiros e 2 casas, ponto como separador")
        @DecimalMin(value = "0.01", message = "deve ser maior que zero")
        String faceValue,

        @Schema(description = "Data de vencimento (ISO-8601); deve ser posterior a hoje", example = "2026-12-30")
        @NotNull(message = "é obrigatória")
        LocalDate dueDate,

        @Schema(description = "Moeda em que o cedente recebe", example = "BRL")
        @NotNull(message = "é obrigatória")
        Currency paymentCurrency) {
}
