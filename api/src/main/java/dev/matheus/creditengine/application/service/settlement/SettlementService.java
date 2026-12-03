package dev.matheus.creditengine.application.service.settlement;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import dev.matheus.creditengine.application.port.out.persistence.ConcurrentUpdateException;
import dev.matheus.creditengine.application.port.out.persistence.ReceivableRepository;
import dev.matheus.creditengine.application.port.out.persistence.SettlementRepository;
import dev.matheus.creditengine.application.port.out.persistence.SettlementRepository.IdempotencyRecord;
import dev.matheus.creditengine.application.service.pricing.PricingOutcome;
import dev.matheus.creditengine.application.service.pricing.PricingCommand;
import dev.matheus.creditengine.application.service.pricing.PricingService;
import dev.matheus.creditengine.application.service.receivable.ReceivableNotFoundException;
import dev.matheus.creditengine.application.shared.Instants;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ReceivableType;
import dev.matheus.creditengine.domain.receivable.Receivable;
import dev.matheus.creditengine.domain.receivable.ReceivableAlreadySettledException;
import dev.matheus.creditengine.domain.settlement.Settlement;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Liquida um recebível (SPEC P8 a P12). A ordem dos passos é a regra:
 *
 * <ol>
 *   <li>Chave de idempotência já usada? Mesmo pedido devolve a liquidação original; outro pedido é 422. Vem antes
 *       do status, para o retry de uma liquidação que deu certo receber 200, e não 409.</li>
 *   <li>Lê o recebível e guarda a versão lida.</li>
 *   <li>Precifica pelo mesmo caminho da simulação, fora de transação: o câmbio pode ir à rede, e nenhuma transação
 *       nem lock fica aberto esperando. Sem cotação válida, sai com 503 sem ter gravado nada.</li>
 *   <li>Numa transação curta, só de escrita: status com a versão lida (optimistic lock), liquidação e chave.</li>
 *   <li>Se outra transação gravou antes, relê a chave para decidir entre replay, 422 e 409.</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SettlementService {

    private final ReceivableRepository receivableRepository;
    private final SettlementRepository settlementRepository;
    private final PricingService pricingService;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    /**
     * Cria o contador de cada moeda e tipo já em zero. Um contador que só nasce na primeira liquidação aparece no
     * Prometheus valendo 1, e o {@code rate()} não vê o aumento de 0 para 1: a primeira liquidação ficaria fora do
     * gráfico.
     */
    @PostConstruct
    void registerCounters() {
        for (Currency currency : Currency.values()) {
            for (ReceivableType type : ReceivableType.values()) {
                settlementsCounter(currency, type);
            }
        }
    }

    private Counter settlementsCounter(Currency currency, ReceivableType type) {
        return meterRegistry.counter("settlements_total", "currency", currency.name(), "type", type.name());
    }

    public SettlementOutcome settle(SettleCommand command) {
        Optional<SettlementOutcome> replay = replayIfKnown(command);
        if (replay.isPresent()) {
            return replay.get();
        }

        Receivable receivable = receivableRepository.findById(command.receivableId())
                .orElseThrow(() -> new ReceivableNotFoundException(command.receivableId()));
        Receivable settled;
        try {
            settled = receivable.settle();
        } catch (ReceivableAlreadySettledException alreadySettled) {
            // Já liquidado: recusa antes de precificar (e de chamar o câmbio à toa). Mas pode ter sido o mesmo pedido,
            // confirmado entre a checagem da chave acima e esta leitura (duplo clique): relê a chave antes do 409.
            return replayIfKnown(command).orElseThrow(() -> alreadySettled);
        }

        PricingOutcome pricing = pricingService.price(new PricingCommand(
                receivable.type(), receivable.faceValue(), receivable.dueDate(), command.paymentCurrency()));
        Instant now = Instants.now(clock);
        Settlement settlement = Settlement.of(receivable, pricing.result(), pricing.settlementDate(),
                pricing.fxQuote(), now);

        try {
            transaction.executeWithoutResult(status -> {
                receivableRepository.updateStatus(settled, now);
                settlementRepository.add(settlement, command.idempotencyKey(), command.requestHash());
            });
        } catch (ConcurrentUpdateException e) {
            return resolveConflict(command, e);
        }

        settlementsCounter(settlement.paymentCurrency(), receivable.type()).increment();
        log.info("Liquidação {} gravada: recebível {}, {} {} (chave {})", settlement.id(), receivable.id(),
                settlement.paidAmount().amount().toPlainString(), settlement.paymentCurrency(),
                command.idempotencyKey());
        return new SettlementOutcome(settlement, false);
    }

    public Settlement find(UUID id) {
        return settlementRepository.findById(id).orElseThrow(() -> new SettlementNotFoundException(id));
    }

    private Optional<SettlementOutcome> replayIfKnown(SettleCommand command) {
        return settlementRepository.findByIdempotencyKey(command.idempotencyKey())
                .map(record -> replay(command, record));
    }

    private SettlementOutcome replay(SettleCommand command, IdempotencyRecord record) {
        if (!record.requestHash().equals(command.requestHash())) {
            throw new IdempotencyKeyReusedException(command.idempotencyKey());
        }
        Settlement original = settlementRepository.findById(record.settlementId())
                .orElseThrow(() -> new IllegalStateException(
                        "Chave de idempotência aponta para liquidação inexistente: " + record.settlementId()));
        log.info("Liquidação {} devolvida pela chave {} (pedido repetido)", original.id(), command.idempotencyKey());
        return new SettlementOutcome(original, true);
    }

    /**
     * Outra transação gravou primeiro. Todo conflito possível (linha do recebível travada pelo UPDATE, UNIQUE da
     * liquidação, chave primária da chave) só falha depois que a outra transação termina, então o que ela gravou já
     * está visível aqui. Se foi o mesmo pedido (duplo clique simultâneo), é um replay; senão, 422 ou 409.
     */
    private SettlementOutcome resolveConflict(SettleCommand command, ConcurrentUpdateException conflict) {
        log.warn("Liquidação do recebível {} perdeu a corrida para outra transação (chave {}): {}",
                command.receivableId(), command.idempotencyKey(), conflict.getMessage());
        return replayIfKnown(command)
                .orElseThrow(() -> new ReceivableAlreadySettledException(command.receivableId()));
    }
}
