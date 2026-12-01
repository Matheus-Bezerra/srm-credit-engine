package dev.matheus.creditengine.adapter.in.web.dto.settlement;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import dev.matheus.creditengine.domain.Currency;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Só o que o operador escolhe. Valor, prazo, taxas e câmbio são calculados no servidor no momento da liquidação;
 * aceitar um valor vindo do cliente permitiria pagar o que a tela mostrou, e não o que vale agora.
 */
@Schema(description = "Recebível a liquidar e moeda em que o cedente recebe")
public record SettleRequest(
        @Schema(description = "Recebível pendente (ver GET /receivables?status=PENDING)")
        @NotNull(message = "é obrigatório")
        UUID receivableId,

        @Schema(description = "Moeda em que o cedente recebe", example = "BRL")
        @NotNull(message = "é obrigatória")
        Currency paymentCurrency) {
}
