package dev.matheus.creditengine.adapter.in.web.format;

import java.math.BigDecimal;

import dev.matheus.creditengine.domain.Money;

/**
 * Formato dos decimais no JSON da API, compartilhado pelos DTOs. Na saída, sempre string e nunca notação
 * científica (um número JSON viraria {@code double} no cliente JavaScript). Na entrada, a regex do valor monetário.
 *
 * <p>Fica no adapter web, e não na aplicação: string com ponto é decisão do transporte HTTP. Outro adapter (um CSV
 * para o administrador, um evento Avro) teria o seu próprio formato. A regra de dinheiro em si (2 casas,
 * HALF_EVEN) é do domínio, em {@code Money}.
 */
public final class Decimals {

    /**
     * Valor monetário recebido como string: até 17 dígitos inteiros e 2 casas, ponto como separador. Espelha
     * {@code NUMERIC(19,2)}; recusar mais casas é melhor que arredondar a entrada em silêncio.
     */
    public static final String MONEY_PATTERN = "^\\d{1,17}(\\.\\d{1,2})?$";
    public static final String MONEY_PATTERN_MESSAGE =
            "deve ser um valor decimal com até 17 dígitos inteiros e 2 casas, ponto como separador";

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
