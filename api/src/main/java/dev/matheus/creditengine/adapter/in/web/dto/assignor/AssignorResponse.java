package dev.matheus.creditengine.adapter.in.web.dto.assignor;

import java.util.UUID;

import dev.matheus.creditengine.domain.assignor.Assignor;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cedente: empresa que vende o recebível ao fundo")
public record AssignorResponse(
        UUID id,
        @Schema(description = "CNPJ, só dígitos", example = "11222333000181") String cnpj,
        @Schema(example = "Alfa Distribuidora de Alimentos Ltda") String name) {

    public static AssignorResponse from(Assignor assignor) {
        return new AssignorResponse(assignor.id(), assignor.cnpj(), assignor.name());
    }
}
