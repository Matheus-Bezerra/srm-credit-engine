package dev.matheus.creditengine.application.port.out.persistence;

/**
 * Outra transação gravou o mesmo dado primeiro: versão do recebível mudou (optimistic lock), liquidação do mesmo
 * recebível ou mesma chave de idempotência já gravadas. O adapter traduz o erro do banco para isto, e a aplicação
 * decide o que responder (replay, 409 ou 422).
 */
public class ConcurrentUpdateException extends RuntimeException {

    public ConcurrentUpdateException(String message, Throwable cause) {
        super(message, cause);
    }
}
