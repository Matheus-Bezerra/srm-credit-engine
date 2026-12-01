package dev.matheus.creditengine.application.shared;

import java.util.List;
import java.util.function.Function;

/**
 * Uma página de resultados, sem depender do {@code Page} do Spring Data: a porta de persistência devolve isto e o
 * adapter web decide o formato do JSON.
 *
 * @param page número da página, a partir de 0
 */
public record PageResult<T>(List<T> content, int page, int size, long totalElements) {

    public int totalPages() {
        return size == 0 ? 0 : (int) ((totalElements + size - 1) / size);
    }

    public <R> PageResult<R> map(Function<? super T, ? extends R> mapper) {
        return new PageResult<>(content.stream().<R>map(mapper).toList(), page, size, totalElements);
    }
}
