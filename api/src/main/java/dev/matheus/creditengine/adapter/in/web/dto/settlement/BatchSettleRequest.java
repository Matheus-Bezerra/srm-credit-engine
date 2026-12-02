package dev.matheus.creditengine.adapter.in.web.dto.settlement;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

/** Cada item é o mesmo pedido da liquidação unitária. O limite de itens e a repetição são checados no serviço. */
@Schema(description = "Lote de recebíveis a liquidar, cada um na sua moeda de pagamento")
public record BatchSettleRequest(
        @ArraySchema(arraySchema = @Schema(description = "De 1 a 100 itens, sem recebível repetido"))
        @NotNull(message = "é obrigatório")
        List<@NotNull(message = "não pode ser nulo") @Valid SettleRequest> settlements) {
}
