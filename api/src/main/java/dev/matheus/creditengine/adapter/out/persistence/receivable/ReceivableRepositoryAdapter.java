package dev.matheus.creditengine.adapter.out.persistence.receivable;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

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
    public PageResult<Receivable> findPage(ReceivableStatus status, int page, int size) {
        PageRequest request = PageRequest.of(page, size, NEWEST_FIRST);
        Page<ReceivableEntity> result = status == null ? jpa.findAll(request) : jpa.findByStatus(status, request);
        return new PageResult<>(result.getContent().stream().map(ReceivableEntity::toDomain).toList(),
                page, size, result.getTotalElements());
    }
}
