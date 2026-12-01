package dev.matheus.creditengine.application.service.receivable;

import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Service;

import dev.matheus.creditengine.application.port.out.persistence.AssignorRepository;
import dev.matheus.creditengine.application.port.out.persistence.ReceivableRepository;
import dev.matheus.creditengine.application.shared.Instants;
import dev.matheus.creditengine.application.shared.PageResult;
import dev.matheus.creditengine.domain.pricing.PricingEngine;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import dev.matheus.creditengine.domain.receivable.Receivable;
import dev.matheus.creditengine.domain.receivable.ReceivableStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReceivableService {

    private final ReceivableRepository receivableRepository;
    private final AssignorRepository assignorRepository;
    private final PricingEngine pricingEngine;
    private final Clock clock;

    /**
     * Cadastra o título como pendente. Vencimento hoje ou no passado é recusado já aqui (422): a liquidação é em D+0
     * e esse título nunca poderia ser liquidado.
     */
    public Receivable register(RegisterReceivableCommand command) {
        pricingEngine.termBetween(SettlementCalendar.today(clock), command.dueDate());
        if (!assignorRepository.existsById(command.assignorId())) {
            throw new AssignorNotFoundException(command.assignorId());
        }
        Receivable receivable = Receivable.register(command.assignorId(), command.type(), command.faceValue(),
                command.dueDate(), Instants.now(clock));
        receivableRepository.add(receivable);
        log.info("Recebível {} cadastrado: {} de {} com vencimento em {}", receivable.id(), receivable.type(),
                receivable.faceValue().amount().toPlainString(), receivable.dueDate());
        return receivable;
    }

    public Receivable find(UUID id) {
        return receivableRepository.findById(id).orElseThrow(() -> new ReceivableNotFoundException(id));
    }

    /** @param status {@code null} = todos */
    public PageResult<Receivable> list(ReceivableStatus status, int page, int size) {
        return receivableRepository.findPage(status, page, size);
    }
}
