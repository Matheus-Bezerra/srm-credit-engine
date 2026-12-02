package dev.matheus.creditengine.adapter.in.web.controller;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import dev.matheus.creditengine.adapter.in.web.api.SettlementApi;
import dev.matheus.creditengine.adapter.in.web.dto.PageResponse;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.BatchSettleRequest;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.BatchSettlementResponse;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.SettleRequest;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.SettlementResponse;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.SettlementStatementParams;
import dev.matheus.creditengine.application.port.out.persistence.SettlementStatementQuery;
import dev.matheus.creditengine.application.service.settlement.BatchSettlementItem;
import dev.matheus.creditengine.application.service.settlement.BatchSettlementService;
import dev.matheus.creditengine.application.service.settlement.SettleCommand;
import dev.matheus.creditengine.application.service.settlement.SettlementOutcome;
import dev.matheus.creditengine.application.service.settlement.SettlementService;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
class SettlementController implements SettlementApi {

    private final SettlementService settlementService;
    private final BatchSettlementService batchSettlementService;
    private final SettlementStatementQuery statementQuery;

    /**
     * A chave chega como {@link UUID}: um valor fora do formato vira 400 antes de chegar aqui, e a gravada é sempre a
     * forma canônica (minúsculas), então "ABC..." e "abc..." são a mesma chave.
     */
    @Override
    public ResponseEntity<SettlementResponse> settle(@RequestHeader(IDEMPOTENCY_KEY) UUID idempotencyKey,
                                                     @Valid @RequestBody SettleRequest request) {
        SettlementOutcome outcome = settlementService.settle(new SettleCommand(
                request.receivableId(), request.paymentCurrency(), idempotencyKey.toString()));
        SettlementResponse body = SettlementResponse.from(outcome.settlement());
        if (outcome.replayed()) {
            return ResponseEntity.ok().header(IDEMPOTENT_REPLAYED, "true").body(body);
        }
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(body.id()).toUri();
        return ResponseEntity.created(location).body(body);
    }

    @Override
    public ResponseEntity<BatchSettlementResponse> settleBatch(@RequestHeader(IDEMPOTENCY_KEY) UUID idempotencyKey,
                                                               @Valid @RequestBody BatchSettleRequest request) {
        List<BatchSettlementItem> items = request.settlements().stream()
                .map(item -> new BatchSettlementItem(item.receivableId(), item.paymentCurrency()))
                .toList();
        BatchSettlementResponse body = BatchSettlementResponse.from(
                batchSettlementService.settle(items, idempotencyKey.toString()));
        // 207: o lote foi processado, mas não por inteiro. Um 200 aqui esconderia os itens recusados.
        return ResponseEntity.status(body.failed() == 0 ? HttpStatus.OK : HttpStatus.MULTI_STATUS).body(body);
    }

    @Override
    public SettlementResponse find(@PathVariable UUID id) {
        return SettlementResponse.from(settlementService.find(id));
    }

    /** Relatório: vai direto à porta de leitura, sem service (não há regra de negócio no meio). */
    @Override
    public PageResponse<SettlementResponse> list(
            @Valid @ModelAttribute SettlementStatementParams params) {
        return PageResponse.from(statementQuery.find(params.toFilter(), params.page(), params.size()),
                SettlementResponse::from);
    }
}
