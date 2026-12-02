package dev.matheus.creditengine.adapter.in.web.controller;

import java.math.BigDecimal;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import dev.matheus.creditengine.adapter.in.web.api.PricingApi;
import dev.matheus.creditengine.adapter.in.web.dto.pricing.SimulationRequest;
import dev.matheus.creditengine.adapter.in.web.dto.pricing.SimulationResponse;
import dev.matheus.creditengine.application.service.pricing.PricingCommand;
import dev.matheus.creditengine.application.service.pricing.PricingService;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.Money;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
class PricingController implements PricingApi {

    private final PricingService pricingService;

    @Override
    public SimulationResponse simulate(@Valid @RequestBody SimulationRequest request) {
        PricingCommand command = new PricingCommand(
                request.receivableType(),
                new Money(new BigDecimal(request.faceValue()), Currency.BRL),
                request.dueDate(),
                request.paymentCurrency());
        return SimulationResponse.from(pricingService.price(command));
    }
}
