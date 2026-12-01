package dev.matheus.creditengine.application.port.out.persistence;

import java.util.Optional;
import java.util.UUID;

import dev.matheus.creditengine.application.shared.PageResult;
import dev.matheus.creditengine.domain.receivable.Receivable;
import dev.matheus.creditengine.domain.receivable.ReceivableStatus;

public interface ReceivableRepository {

    void add(Receivable receivable);

    Optional<Receivable> findById(UUID id);

    /**
     * Mais recentes primeiro.
     *
     * @param status {@code null} = todos
     */
    PageResult<Receivable> findPage(ReceivableStatus status, int page, int size);
}
