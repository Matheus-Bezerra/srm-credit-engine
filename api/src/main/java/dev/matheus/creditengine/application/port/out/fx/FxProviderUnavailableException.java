package dev.matheus.creditengine.application.port.out.fx;

/** O provedor de câmbio não entregou a cotação (timeout, erro ou circuito aberto). */
public class FxProviderUnavailableException extends RuntimeException {

    public FxProviderUnavailableException(String message) {
        super(message);
    }

    public FxProviderUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
