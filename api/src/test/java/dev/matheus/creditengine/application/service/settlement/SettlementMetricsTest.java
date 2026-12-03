package dev.matheus.creditengine.application.service.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Clock;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

import dev.matheus.creditengine.application.port.out.persistence.ReceivableRepository;
import dev.matheus.creditengine.application.port.out.persistence.SettlementRepository;
import dev.matheus.creditengine.application.service.pricing.PricingService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class SettlementMetricsTest {

    /**
     * Sem isto o contador nasce valendo 1 na primeira liquidação, e o {@code rate()} do Prometheus não enxerga o
     * aumento: a primeira liquidação de cada moeda e tipo sumia do gráfico.
     */
    @Test
    void everyCurrencyAndTypeStartsAtZeroBeforeTheFirstSettlement() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        new SettlementService(mock(ReceivableRepository.class), mock(SettlementRepository.class),
                mock(PricingService.class), mock(TransactionTemplate.class), Clock.systemUTC(), registry)
                .registerCounters();

        assertThat(registry.find("settlements_total").counters())
                .hasSize(4)
                .allSatisfy(counter -> assertThat(counter.count()).isZero())
                .extracting(Counter::getId)
                .extracting(id -> id.getTag("currency") + "/" + id.getTag("type"))
                .containsExactlyInAnyOrder("BRL/DUPLICATA_MERCANTIL", "BRL/CHEQUE_PRE_DATADO",
                        "USD/DUPLICATA_MERCANTIL", "USD/CHEQUE_PRE_DATADO");
    }
}
