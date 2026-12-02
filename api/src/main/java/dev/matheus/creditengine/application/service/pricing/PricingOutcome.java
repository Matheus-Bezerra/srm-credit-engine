package dev.matheus.creditengine.application.service.pricing;

import java.time.LocalDate;

import dev.matheus.creditengine.domain.fx.FxQuote;
import dev.matheus.creditengine.domain.pricing.PricingResult;

/**
 * @param fxQuote cotação usada, com vigência e origem; {@code null} em pagamento em BRL
 */
public record PricingOutcome(LocalDate settlementDate, PricingResult result, FxQuote fxQuote) {
}
