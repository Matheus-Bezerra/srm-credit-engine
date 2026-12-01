package dev.matheus.creditengine.application.service.settlement;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Liquida um lote item a item (SPEC P9): cada item passa pela mesma liquidação unitária, com a sua própria transação.
 * Um item recusado (já liquidado, vencido, sem câmbio) não desfaz nem bloqueia os outros. Liquidar o lote inteiro
 * numa transação faria um título ruim travar o pagamento de todos os outros cedentes.
 *
 * <p>Idempotência: a chave de cada item é derivada da chave do lote e do recebível. Reenviar o mesmo lote devolve,
 * item a item, as liquidações já feitas e tenta de novo só os itens que falharam.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BatchSettlementService {

    public static final int MAX_ITEMS = 100;

    private final SettlementService settlementService;

    public List<BatchItemResult> settle(List<BatchSettlementItem> items, String batchKey) {
        requireValid(items);
        List<BatchItemResult> results = new ArrayList<>(items.size());
        for (BatchSettlementItem item : items) {
            results.add(settleItem(item, batchKey));
        }
        long failed = results.stream().filter(result -> !result.succeeded()).count();
        log.info("Lote {} processado: {} itens, {} com falha", batchKey, results.size(), failed);
        return results;
    }

    /**
     * A chave do item é {@code <chave do lote>/<recebível>}. Ela nunca colide com a chave de uma liquidação unitária,
     * que é um UUID puro, e o mesmo recebível em outro lote ganha outra chave.
     */
    static String itemKey(String batchKey, UUID receivableId) {
        return batchKey + "/" + receivableId;
    }

    private BatchItemResult settleItem(BatchSettlementItem item, String batchKey) {
        try {
            SettlementOutcome outcome = settlementService.settle(new SettleCommand(
                    item.receivableId(), item.paymentCurrency(), itemKey(batchKey, item.receivableId())));
            return BatchItemResult.success(item.receivableId(), outcome);
        } catch (RuntimeException e) {
            // Não é exceção engolida: vira o status e o problema deste item na resposta, e o lote segue.
            log.warn("Item do lote {} recusado: recebível {}: {}", batchKey, item.receivableId(), e.getMessage());
            return BatchItemResult.failure(item.receivableId(), e);
        }
    }

    /** Recusa o lote inteiro antes de liquidar qualquer item, para não deixar um lote inválido pela metade. */
    private static void requireValid(List<BatchSettlementItem> items) {
        if (items.isEmpty() || items.size() > MAX_ITEMS) {
            throw new InvalidBatchException("O lote deve ter de 1 a " + MAX_ITEMS + " itens; veio com " + items.size());
        }
        Set<UUID> seen = new HashSet<>();
        for (BatchSettlementItem item : items) {
            if (!seen.add(item.receivableId())) {
                throw new InvalidBatchException("O recebível " + item.receivableId()
                        + " aparece mais de uma vez no lote");
            }
        }
    }
}
