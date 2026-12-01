package dev.matheus.creditengine.application.service.pricing;

import java.time.LocalDate;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;

public record SimulationCommand(ReceivableType type, Money faceValue, LocalDate dueDate, Currency paymentCurrency) {
}
