package dev.matheus.creditengine.adapter.out.persistence.assignor;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Repository;

import dev.matheus.creditengine.application.port.out.persistence.AssignorRepository;
import dev.matheus.creditengine.domain.assignor.Assignor;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
class AssignorRepositoryAdapter implements AssignorRepository {

    private final AssignorJpaRepository jpa;

    @Override
    public List<Assignor> findAll() {
        return jpa.findAllByOrderByNameAsc().stream()
                .map(entity -> new Assignor(entity.getId(), entity.getCnpj(), entity.getName()))
                .toList();
    }

    @Override
    public boolean existsById(UUID id) {
        return jpa.existsById(id);
    }
}
