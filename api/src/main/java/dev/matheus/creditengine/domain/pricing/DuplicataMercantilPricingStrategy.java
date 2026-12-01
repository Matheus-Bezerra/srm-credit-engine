package dev.matheus.creditengine.domain.pricing;

import java.math.BigDecimal;

import dev.matheus.creditengine.domain.ReceivableType;

public final class DuplicataMercantilPricingStrategy implements PricingStrategy {

    private static final BigDecimal SPREAD = new BigDecimal("0.015");

    @Override
    public ReceivableType type() {
        return ReceivableType.DUPLICATA_MERCANTIL;
    }

    @Override
    public BigDecimal spread() {
        return SPREAD;
    }
}
