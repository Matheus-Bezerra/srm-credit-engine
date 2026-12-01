package dev.matheus.creditengine.adapter.in.web.dto;

import java.util.List;
import java.util.function.Function;

import dev.matheus.creditengine.application.shared.PageResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Uma página de resultados (paginação no servidor)")
public record PageResponse<T>(
        List<T> content,
        @Schema(description = "Número da página, a partir de 0", example = "0") int page,
        @Schema(description = "Itens por página", example = "20") int size,
        @Schema(description = "Total de itens em todas as páginas", example = "42") long totalElements,
        @Schema(description = "Total de páginas", example = "3") int totalPages) {

    public static <D, T> PageResponse<T> from(PageResult<D> page, Function<? super D, ? extends T> mapper) {
        PageResult<T> mapped = page.map(mapper);
        return new PageResponse<>(mapped.content(), mapped.page(), mapped.size(), mapped.totalElements(),
                mapped.totalPages());
    }
}
