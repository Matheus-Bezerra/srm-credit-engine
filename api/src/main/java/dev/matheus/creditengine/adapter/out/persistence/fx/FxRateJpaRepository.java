package dev.matheus.creditengine.adapter.out.persistence.fx;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import dev.matheus.creditengine.domain.Currency;

interface FxRateJpaRepository extends JpaRepository<FxRateEntity, UUID> {

    // ON CONFLICT não existe em JPQL. Com ele, duas requisições gravando a mesma publicação ao mesmo tempo não
    // geram erro nem linha duplicada; o retorno (0 ou 1) diz se esta gravou.
    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = """
            INSERT INTO fx_rates (id, base_currency, quote_currency, rate, valid_from, source)
            VALUES (:id, CAST(:base AS currency), CAST(:quote AS currency), :rate, :validFrom,
                    CAST(:source AS fx_rate_source))
            ON CONFLICT (base_currency, quote_currency, valid_from) DO NOTHING
            """)
    int insertIfAbsent(@Param("id") UUID id,
                       @Param("base") String base,
                       @Param("quote") String quote,
                       @Param("rate") BigDecimal rate,
                       @Param("validFrom") Instant validFrom,
                       @Param("source") String source);

    Optional<FxRateEntity> findFirstByBaseCurrencyAndQuoteCurrencyAndValidFromLessThanEqualOrderByValidFromDesc(
            Currency baseCurrency, Currency quoteCurrency, Instant at);
}
