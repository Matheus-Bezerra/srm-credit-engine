package dev.matheus.creditengine.adapter.in.web.controller;

import java.math.BigDecimal;
import java.net.URI;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import dev.matheus.creditengine.adapter.in.web.api.ReceivableApi;
import dev.matheus.creditengine.adapter.in.web.dto.PageResponse;
import dev.matheus.creditengine.adapter.in.web.dto.receivable.ReceivableQuery;
import dev.matheus.creditengine.adapter.in.web.dto.receivable.ReceivableResponse;
import dev.matheus.creditengine.adapter.in.web.dto.receivable.RegisterReceivableRequest;
import dev.matheus.creditengine.application.service.receivable.ReceivableService;
import dev.matheus.creditengine.application.service.receivable.RegisterReceivableCommand;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.receivable.Receivable;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
class ReceivableController implements ReceivableApi {

    private final ReceivableService receivableService;

    @Override
    public ResponseEntity<ReceivableResponse> register(@Valid @RequestBody RegisterReceivableRequest request) {
        Receivable receivable = receivableService.register(new RegisterReceivableCommand(
                request.assignorId(),
                request.receivableType(),
                new Money(new BigDecimal(request.faceValue()), Currency.BRL),
                request.dueDate()));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(receivable.id()).toUri();
        return ResponseEntity.created(location).body(ReceivableResponse.from(receivable));
    }

    @Override
    public ReceivableResponse find(@PathVariable UUID id) {
        return ReceivableResponse.from(receivableService.find(id));
    }

    @Override
    public PageResponse<ReceivableResponse> list(@Valid @ModelAttribute ReceivableQuery query) {
        return PageResponse.from(receivableService.list(query.status(), query.page(), query.size()),
                ReceivableResponse::from);
    }
}
