package dev.matheus.creditengine.application.service.receivable;

import java.time.LocalDate;
import java.util.UUID;

import dev.matheus.creditengine.domain.Money;
import dev.matheus.creditengine.domain.ReceivableType;

public record RegisterReceivableCommand(UUID assignorId, ReceivableType type, Money faceValue, LocalDate dueDate) {
}
