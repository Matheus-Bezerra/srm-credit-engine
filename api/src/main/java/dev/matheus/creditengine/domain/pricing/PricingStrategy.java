package dev.matheus.creditengine.domain.pricing;

import java.math.BigDecimal;

import dev.matheus.creditengine.domain.ReceivableType;

/**
 * Regra de risco de um tipo de recebível, separada do cálculo (SPEC P3). Um tipo novo é uma nova implementação;
 * o {@link PricingEngine} não muda.
 */
public interface PricingStrategy {

    ReceivableType type();

    /** Spread mensal como fração (0.015 = 1,5% a.m.). */
    BigDecimal spread();
}
