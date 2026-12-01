package dev.matheus.creditengine.application.service.receivable;

import java.util.UUID;

/** Recebível inexistente. Resposta 404. */
public class ReceivableNotFoundException extends RuntimeException {

    public ReceivableNotFoundException(UUID id) {
        super("Recebível " + id + " não encontrado");
    }
}
