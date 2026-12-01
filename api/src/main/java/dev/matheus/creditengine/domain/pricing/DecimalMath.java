package dev.matheus.creditengine.domain.pricing;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * {@code exp} e {@code ln} em {@link BigDecimal}, que o JDK não oferece. Calcula com 50 dígitos e devolve em
 * {@link MathContext#DECIMAL128} (34 dígitos), muito acima dos centavos (SPEC P4).
 */
final class DecimalMath {

    private static final MathContext WORK = new MathContext(50, RoundingMode.HALF_EVEN);
    private static final MathContext RESULT = MathContext.DECIMAL128;
    private static final BigDecimal EPSILON = new BigDecimal("1E-55");
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal HALF = new BigDecimal("0.5");

    private DecimalMath() {
    }

    /**
     * {@code base^term}. Prazo em meses inteiros usa a potência inteira (exata); prazo fracionário usa
     * {@code exp(meses · ln(base))}.
     */
    static BigDecimal pow(BigDecimal base, Term term) {
        if (term.isWholeMonths()) {
            return base.pow(term.wholeMonths(), RESULT);
        }
        return exp(term.months().multiply(ln(base), WORK));
    }

    /**
     * Logaritmo natural por {@code ln(x) = 2·atanh(z)}, com {@code z = (x−1)/(x+1)} e
     * {@code atanh(z) = z + z³/3 + z⁵/5 + ...}. Para os fatores do motor (x ≈ 1,03) z ≈ 0,015 e a série converge em
     * poucos termos.
     */
    static BigDecimal ln(BigDecimal x) {
        if (x.signum() <= 0) {
            throw new IllegalArgumentException("ln definido só para valores positivos: " + x.toPlainString());
        }
        BigDecimal z = x.subtract(BigDecimal.ONE).divide(x.add(BigDecimal.ONE), WORK);
        BigDecimal zSquared = z.multiply(z, WORK);
        BigDecimal power = z;
        BigDecimal sum = z;
        for (int n = 3; ; n += 2) {
            power = power.multiply(zSquared, WORK);
            BigDecimal term = power.divide(BigDecimal.valueOf(n), WORK);
            if (term.abs().compareTo(EPSILON) < 0) {
                break;
            }
            sum = sum.add(term, WORK);
        }
        return sum.multiply(TWO, RESULT);
    }

    /**
     * Exponencial por série de Taylor com redução de argumento: divide {@code y} por 2 até |r| ≤ 0,5, soma a série
     * e eleva ao quadrado o mesmo número de vezes ({@code e^y = (e^r)^(2^k)}).
     */
    static BigDecimal exp(BigDecimal y) {
        BigDecimal r = y;
        int halvings = 0;

        while (r.abs().compareTo(HALF) > 0) {
            r = r.divide(TWO, WORK);
            halvings++;
        }

        BigDecimal term = BigDecimal.ONE;
        BigDecimal sum = BigDecimal.ONE;

        for (int n = 1; term.abs().compareTo(EPSILON) >= 0; n++) {
            term = term.multiply(r, WORK).divide(BigDecimal.valueOf(n), WORK);
            sum = sum.add(term, WORK);
        }

        for (int i = 0; i < halvings; i++) {
            sum = sum.multiply(sum, WORK);
        }
        
        return sum.round(RESULT);
    }
}
