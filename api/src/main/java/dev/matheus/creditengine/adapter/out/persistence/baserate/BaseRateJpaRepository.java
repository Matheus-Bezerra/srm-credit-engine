package dev.matheus.creditengine.adapter.out.persistence.baserate;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface BaseRateJpaRepository extends JpaRepository<BaseRateEntity, UUID> {

    Optional<BaseRateEntity> findFirstByValidFromLessThanEqualOrderByValidFromDesc(Instant at);
}
