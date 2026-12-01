package dev.matheus.creditengine.application.port.out.persistence;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import dev.matheus.creditengine.application.shared.PageResult;
import dev.matheus.creditengine.domain.receivable.Receivable;
import dev.matheus.creditengine.domain.receivable.ReceivableStatus;

public interface ReceivableRepository {

    void add(Receivable receivable);

    Optional<Receivable> findById(UUID id);

    /**
     * Grava o novo status, desde que a versão no banco ainda seja a {@code version} do objeto (a lida antes de
     * precificar). O UPDATE trava a linha até o fim da transação: uma segunda liquidação do mesmo título espera aqui
     * e, quando a primeira confirma, falha.
     *
     * @throws ConcurrentUpdateException se outra transação alterou o título depois da leitura
     */
    void updateStatus(Receivable receivable, Instant updatedAt);

    /**
     * Mais recentes primeiro.
     *
     * @param status {@code null} = todos
     */
    PageResult<Receivable> findPage(ReceivableStatus status, int page, int size);
}
