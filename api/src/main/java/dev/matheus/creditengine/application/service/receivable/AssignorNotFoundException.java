package dev.matheus.creditengine.application.service.receivable;

import java.util.UUID;

/**
 * O cadastro aponta para um cedente que não existe. Resposta 422, não 404: o recurso pedido (o cadastro) é válido
 * como formato; quem está errado é uma referência dentro do corpo.
 */
public class AssignorNotFoundException extends RuntimeException {

    public AssignorNotFoundException(UUID id) {
        super("Cedente " + id + " não cadastrado");
    }
}
