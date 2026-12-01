package dev.matheus.creditengine.adapter.out.persistence.receivable;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import dev.matheus.creditengine.domain.receivable.ReceivableStatus;

interface ReceivableJpaRepository extends JpaRepository<ReceivableEntity, UUID> {

    Page<ReceivableEntity> findByStatus(ReceivableStatus status, Pageable pageable);
}
