package dev.matheus.creditengine.application.service.fx;

/** Cotação manual bem formada, mas que o sistema não aceita (par não operado, vigência futura). Resposta 422. */
public class InvalidFxRateException extends RuntimeException {

    public InvalidFxRateException(String message) {
        super(message);
    }
}
