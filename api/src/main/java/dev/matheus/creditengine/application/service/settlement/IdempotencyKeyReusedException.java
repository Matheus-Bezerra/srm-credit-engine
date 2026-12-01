package dev.matheus.creditengine.application.service.settlement;

/**
 * Mesma chave de idempotência com outro pedido (SPEC P10). Resposta 422: devolver a liquidação antiga esconderia um
 * erro do cliente, que reaproveitou a chave para outra operação.
 */
public class IdempotencyKeyReusedException extends RuntimeException {

    public IdempotencyKeyReusedException(String idempotencyKey) {
        super("A chave de idempotência " + idempotencyKey + " já foi usada em outro pedido de liquidação. "
                + "Gere uma nova chave para cada liquidação");
    }
}
