package dev.matheus.creditengine.adapter.out.persistence.assignor;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface AssignorJpaRepository extends JpaRepository<AssignorEntity, UUID> {

    List<AssignorEntity> findAllByOrderByNameAsc();
}
