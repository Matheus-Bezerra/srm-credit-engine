package dev.matheus.creditengine.application.service.settlement;

/**
 * Lote recusado inteiro, antes de liquidar qualquer item. Resposta 400: o cliente corrige o lote e reenvia.
 */
public class InvalidBatchException extends RuntimeException {

    public InvalidBatchException(String message) {
        super(message);
    }
}
