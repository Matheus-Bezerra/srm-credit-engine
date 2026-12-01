package dev.matheus.creditengine.domain.receivable;

import java.util.UUID;

/** Um título é liquidado no máximo uma vez (SPEC P9). Resposta 409: conflita com o que já está gravado. */
public class ReceivableAlreadySettledException extends RuntimeException {

    public ReceivableAlreadySettledException(UUID id) {
        super("O recebível " + id + " já foi liquidado");
    }
}
