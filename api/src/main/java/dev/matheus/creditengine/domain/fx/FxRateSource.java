package dev.matheus.creditengine.domain.fx;

/** Origem de uma cotação. Espelha o enum {@code fx_rate_source} do banco e é gravada junto da taxa (SPEC P6). */
public enum FxRateSource {
    /** Provedor simulado, atrás da porta {@code FxRateProvider}. */
    MOCK,
    /** Informada pelo operador no endpoint de atualização manual. */
    MANUAL
}
