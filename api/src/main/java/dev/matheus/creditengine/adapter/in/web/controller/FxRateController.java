package dev.matheus.creditengine.adapter.in.web.controller;

import java.math.BigDecimal;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dev.matheus.creditengine.adapter.in.web.api.FxRateApi;
import dev.matheus.creditengine.adapter.in.web.dto.fx.FxRateResponse;
import dev.matheus.creditengine.adapter.in.web.dto.fx.ManualFxRateRequest;
import dev.matheus.creditengine.application.service.fx.FxRateService;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
class FxRateController implements FxRateApi {

    private final FxRateService fxRateService;

    @Override
    public FxRateResponse current(@RequestParam(defaultValue = "USD") Currency base,
                                  @RequestParam(defaultValue = "BRL") Currency quote) {
        return FxRateResponse.from(fxRateService.currentRate(base, quote));
    }

    @Override
    @ResponseStatus(HttpStatus.CREATED)
    public FxRateResponse registerManual(@Valid @RequestBody ManualFxRateRequest request) {
        return FxRateResponse.from(fxRateService.registerManual(
                request.baseCurrency(),
                request.quoteCurrency(),
                new BigDecimal(request.rate()),
                request.validFrom() == null ? null : SettlementCalendar.toInstant(request.validFrom())));
    }
}
