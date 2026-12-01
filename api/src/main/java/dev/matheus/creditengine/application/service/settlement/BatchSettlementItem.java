package dev.matheus.creditengine.application.service.settlement;

import java.util.UUID;

import dev.matheus.creditengine.domain.Currency;

public record BatchSettlementItem(UUID receivableId, Currency paymentCurrency) {
}
