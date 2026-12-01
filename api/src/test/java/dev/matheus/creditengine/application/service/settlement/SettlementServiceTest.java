package dev.matheus.creditengine.application.service.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

import dev.matheus.creditengine.application.port.out.persistence.ConcurrentUpdateException;
import dev.matheus.creditengine.application.port.out.persistence.ReceivableRepository;
import dev.matheus.creditengine.application.port.out.persistence.SettlementRepository;
import dev.matheus.creditengine.application.port.out.persistence.SettlementRepository.IdempotencyRecord;
import dev.matheus.creditengine.application.service.pricing.Simulation;
import dev.matheus.creditengine.application.service.pricing.SimulationService;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.pricing.PricingResult;
import dev.matheus.creditengine.domain.pricing.Term;
import dev.matheus.creditengine.domain.receivable.Receivable;
import dev.matheus.creditengine.domain.receivable.ReceivableAlreadySettledException;
import dev.matheus.creditengine.domain.settlement.Settlement;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/**
 * As janelas de corrida da idempotência, na ordem exata. Com threads reais elas acontecem, mas não sob comando; aqui
 * cada passo é forçado. O teste com threads e Postgres fica no {@code SettlementConcurrencyTest}.
 *
 * <p>Cenário: o pedido A, com a chave K, confirma enquanto o pedido B, com a mesma K, ainda está no meio do caminho.
 */
class SettlementServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-15T15:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 1, 15);

    private final ReceivableRepository receivables = mock(ReceivableRepository.class);
    private final SettlementRepository settlements = mock(SettlementRepository.class);
    private final SimulationService simulationService = mock(SimulationService.class);
    private final TransactionTemplate transaction = mock(TransactionTemplate.class);
    private final SettlementService service = new SettlementService(receivables, settlements, simulationService,
            transaction, Clock.fixed(NOW, ZoneOffset.UTC), new SimpleMeterRegistry());

    private final Receivable pending = Receivable.register(UUID.randomUUID(), ReceivableType.DUPLICATA_MERCANTIL,
            new Money(new BigDecimal("100000.00"), Currency.BRL), TODAY.plusDays(90), NOW);
    private final SettleCommand command = new SettleCommand(pending.id(), Currency.BRL, UUID.randomUUID().toString());
    private final Settlement original = Settlement.of(pending, pricing(), TODAY, null, NOW);

    /** A confirma entre a checagem da chave de B e a leitura do recebível: B vê o título já liquidado. */
    @Test
    void sameRequestCommittedBetweenKeyCheckAndReceivableReadIsReplayedNotConflict() {
        when(settlements.findByIdempotencyKey(command.idempotencyKey()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(new IdempotencyRecord(command.requestHash(), original.id())));
        when(receivables.findById(pending.id())).thenReturn(Optional.of(pending.settle()));
        when(settlements.findById(original.id())).thenReturn(Optional.of(original));

        SettlementOutcome outcome = service.settle(command);

        assertThat(outcome.replayed()).isTrue();
        assertThat(outcome.settlement().id()).isEqualTo(original.id());
        verify(simulationService, never()).simulate(any());
    }

    /** A confirma enquanto B espera o lock do UPDATE: a escrita de B falha, e B devolve a liquidação de A. */
    @Test
    void sameRequestCommittedWhileWaitingForTheLockIsReplayed() {
        when(settlements.findByIdempotencyKey(command.idempotencyKey()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(new IdempotencyRecord(command.requestHash(), original.id())));
        when(receivables.findById(pending.id())).thenReturn(Optional.of(pending));
        when(simulationService.simulate(any())).thenReturn(new Simulation(TODAY, pricing(), null));
        doThrow(new ConcurrentUpdateException("versão mudou", null)).when(transaction).executeWithoutResult(any());
        when(settlements.findById(original.id())).thenReturn(Optional.of(original));

        SettlementOutcome outcome = service.settle(command);

        assertThat(outcome.replayed()).isTrue();
        assertThat(outcome.settlement().id()).isEqualTo(original.id());
    }

    /** Liquidado por outra chave (outro operador): aí sim é conflito. */
    @Test
    void settledByAnotherKeyIsConflict() {
        when(settlements.findByIdempotencyKey(command.idempotencyKey())).thenReturn(Optional.empty());
        when(receivables.findById(pending.id())).thenReturn(Optional.of(pending.settle()));

        assertThatThrownBy(() -> service.settle(command)).isInstanceOf(ReceivableAlreadySettledException.class);
    }

    private static PricingResult pricing() {
        Money presentValue = new Money(new BigDecimal("92859.94"), Currency.BRL);
        return new PricingResult(new Term(90), new BigDecimal("0.01"), new BigDecimal("0.015"), presentValue,
                new Money(new BigDecimal("7140.06"), Currency.BRL), presentValue, null);
    }
}
