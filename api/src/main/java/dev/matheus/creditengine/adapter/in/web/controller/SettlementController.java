package dev.matheus.creditengine.adapter.in.web.controller;

import java.net.URI;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import dev.matheus.creditengine.adapter.in.web.api.SettlementApi;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.SettleRequest;
import dev.matheus.creditengine.adapter.in.web.dto.settlement.SettlementResponse;
import dev.matheus.creditengine.application.service.settlement.SettleCommand;
import dev.matheus.creditengine.application.service.settlement.SettlementOutcome;
import dev.matheus.creditengine.application.service.settlement.SettlementService;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
class SettlementController implements SettlementApi {

    private final SettlementService settlementService;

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
    public SettlementResponse find(@PathVariable UUID id) {
        return SettlementResponse.from(settlementService.find(id));
    }
}
