package dev.matheus.creditengine.domain.exception;

/** Entrada que o motor de precificação não aceita (valor, taxa ou câmbio incoerentes). */
public class InvalidPricingInputException extends RuntimeException {

    public InvalidPricingInputException(String message) {
        super(message);
    }
}
