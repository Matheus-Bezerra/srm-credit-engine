package dev.matheus.creditengine.adapter.in.web.format;

import java.math.BigDecimal;

import dev.matheus.creditengine.domain.Money;

/**
 * Formato dos decimais no JSON da API, compartilhado pelos DTOs: sempre string e nunca notação científica (um número
 * JSON viraria {@code double} no cliente JavaScript).
 *
 * <p>Fica no adapter web, e não na aplicação: string com ponto é decisão do transporte HTTP. Outro adapter (um CSV
 * para o administrador, um evento Avro) teria o seu próprio formato. A regra de dinheiro em si (2 casas,
 * HALF_EVEN) é do domínio, em {@code Money}.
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
