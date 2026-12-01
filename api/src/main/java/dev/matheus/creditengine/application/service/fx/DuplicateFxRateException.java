package dev.matheus.creditengine.application.service.fx;

import java.time.Instant;

import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;

/** Já existe cotação do par com a mesma vigência. Resposta 409: a cotação gravada é auditável e não é sobrescrita. */
public class DuplicateFxRateException extends RuntimeException {

    public DuplicateFxRateException(Currency base, Currency quote, Instant validFrom) {
        super("Já existe cotação " + base + "/" + quote + " com vigência a partir de " + SettlementCalendar.format(validFrom));
    }
}
