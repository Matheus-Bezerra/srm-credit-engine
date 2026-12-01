package dev.matheus.creditengine.adapter.in.web.dto;

import java.math.BigDecimal;

import dev.matheus.creditengine.domain.Money;

/**
 * Formatação de decimais para o JSON: sempre string, nunca notação científica. Público porque as respostas de
 * {@code pricing} e de {@code fx} usam os mesmos formatos.
 */
public final class Decimals {

    private Decimals() {
    }

    /** Valor monetário com as 2 casas fixas: "92859.94", "100.00". */
    public static String money(Money money) {
        return money.amount().toPlainString();
    }

    /** Taxa sem os zeros de preenchimento do NUMERIC: 0.01000000 vira "0.01". */
    public static String rate(BigDecimal rate) {
        return rate.stripTrailingZeros().toPlainString();
    }
}
