package dev.matheus.creditengine.domain.pricing;

import java.math.BigDecimal;

import dev.matheus.creditengine.domain.ReceivableType;

public final class ChequePreDatadoPricingStrategy implements PricingStrategy {

    private static final BigDecimal SPREAD = new BigDecimal("0.025");

    @Override
    public ReceivableType type() {
        return ReceivableType.CHEQUE_PRE_DATADO;
    }

    @Override
    public BigDecimal spread() {
        return SPREAD;
    }
}
