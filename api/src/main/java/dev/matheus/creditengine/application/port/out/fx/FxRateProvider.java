package dev.matheus.creditengine.application.port.out.fx;

import dev.matheus.creditengine.domain.Currency;

/**
 * Fonte externa de cotações (SPEC P6). Hoje é um mock; trocar por PTAX ou spot (Q4) é uma nova implementação,
 * sem mexer no motor nem na liquidação. Quem implementa traduz qualquer falha de comunicação em
 * {@link FxProviderUnavailableException}.
 */
public interface FxRateProvider {

    /** Cotação mais recente publicada para o par: {@code rate} unidades de {@code quote} por 1 {@code base}. */
    ProvidedRate fetchRate(Currency base, Currency quote);
}
