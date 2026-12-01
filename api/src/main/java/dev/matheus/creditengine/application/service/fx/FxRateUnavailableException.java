package dev.matheus.creditengine.application.service.fx;

/** Não há cotação utilizável: o provedor falhou e a última gravada passou da janela de validade (SPEC P7/P8, 503). */
public class FxRateUnavailableException extends RuntimeException {

    public FxRateUnavailableException(String message) {
        super(message);
    }
}
