package dev.matheus.creditengine.adapter.out.persistence.receivable;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import dev.matheus.creditengine.application.port.out.persistence.ConcurrentUpdateException;
import dev.matheus.creditengine.application.port.out.persistence.ReceivableRepository;
import dev.matheus.creditengine.application.shared.PageResult;
import dev.matheus.creditengine.domain.receivable.Receivable;
import dev.matheus.creditengine.domain.receivable.ReceivableStatus;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
class ReceivableRepositoryAdapter implements ReceivableRepository {

    // O id desempata títulos cadastrados no mesmo instante; sem ele, a mesma linha poderia aparecer em duas páginas.
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final ReceivableJpaRepository jpa;

    @Override
    public void add(Receivable receivable) {
        jpa.save(ReceivableEntity.newFrom(receivable));
    }

    @Override
    public Optional<Receivable> findById(UUID id) {
        return jpa.findById(id).map(ReceivableEntity::toDomain);
    }

    @Override
    public void updateStatus(Receivable receivable, Instant updatedAt) {
        ReceivableEntity entity = jpa.findById(receivable.id())
                .orElseThrow(() -> new IllegalStateException("Recebível sumiu: " + receivable.id()));
        // A versão lida antes de precificar precisa ser a atual: se mudou, o preço foi calculado sobre um estado velho.
        if (entity.getVersion() != receivable.version()) {
            throw new ConcurrentUpdateException("O recebível " + receivable.id() + " mudou desde a leitura (versão "
                    + receivable.version() + ", agora " + entity.getVersion() + ")", null);
        }
        entity.changeStatus(receivable.status(), updatedAt);
        try {
            // flush agora: o UPDATE ... WHERE version = ? sai aqui e trava a linha; se outra transação confirmou no
            // meio do caminho, a falha aparece neste ponto e não no commit.
            jpa.saveAndFlush(entity);
        } catch (OptimisticLockingFailureException e) {
            throw new ConcurrentUpdateException("O recebível " + receivable.id() + " foi alterado por outra transação",
                    e);
        }
    }

    @Override
    public PageResult<Receivable> findPage(ReceivableStatus status, int page, int size) {
        PageRequest request = PageRequest.of(page, size, NEWEST_FIRST);
        Page<ReceivableEntity> result = status == null ? jpa.findAll(request) : jpa.findByStatus(status, request);
        return new PageResult<>(result.getContent().stream().map(ReceivableEntity::toDomain).toList(),
                page, size, result.getTotalElements());
    }
}
