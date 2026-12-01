package dev.matheus.creditengine.application.service.settlement;

import java.util.UUID;

/** Liquidação inexistente. Resposta 404. */
public class SettlementNotFoundException extends RuntimeException {

    public SettlementNotFoundException(UUID id) {
        super("Liquidação " + id + " não encontrada");
    }
}
