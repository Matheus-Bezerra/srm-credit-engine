package dev.matheus.creditengine.adapter.in.web.controller;

import java.math.BigDecimal;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import dev.matheus.creditengine.adapter.in.web.api.PricingApi;
import dev.matheus.creditengine.adapter.in.web.dto.pricing.SimulationRequest;
import dev.matheus.creditengine.adapter.in.web.dto.pricing.SimulationResponse;
import dev.matheus.creditengine.application.service.pricing.SimulationCommand;
import dev.matheus.creditengine.application.service.pricing.SimulationService;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.Money;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
class PricingController implements PricingApi {

    private final SimulationService simulationService;

    @Override
    public SimulationResponse simulate(@Valid @RequestBody SimulationRequest request) {
        SimulationCommand command = new SimulationCommand(
                request.receivableType(),
                new Money(new BigDecimal(request.faceValue()), Currency.BRL),
                request.dueDate(),
                request.paymentCurrency());
        return SimulationResponse.from(simulationService.simulate(command));
    }
}
