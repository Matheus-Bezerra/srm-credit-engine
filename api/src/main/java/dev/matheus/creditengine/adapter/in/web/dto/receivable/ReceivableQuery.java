package dev.matheus.creditengine.adapter.in.web.dto.receivable;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import dev.matheus.creditengine.domain.receivable.ReceivableStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Filtros e página da listagem, vindos da query string. Como objeto (e não três {@code @RequestParam}), a validação
 * sai no mesmo 400 com erro por campo do corpo das outras rotas.
 */
public record ReceivableQuery(
        @Schema(description = "Filtra pelo status; omitido = todos", example = "PENDING")
        ReceivableStatus status,

        @Schema(description = "Página, a partir de 0", defaultValue = "0")
        @Min(value = 0, message = "deve ser maior ou igual a 0")
        Integer page,

        @Schema(description = "Itens por página, de 1 a 100", defaultValue = "20")
        @Min(value = 1, message = "deve estar entre 1 e 100")
        @Max(value = 100, message = "deve estar entre 1 e 100")
        Integer size) {

    public ReceivableQuery {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
