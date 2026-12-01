package dev.matheus.creditengine.domain.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.MathContext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DecimalMathTest {

    private static final BigDecimal TOLERANCE = new BigDecimal("1E-30");

    // Constantes publicadas (OEIS A002162 e A001113), truncadas em 34 dígitos significativos.
    @Test
    void matchesKnownConstants() {
        assertThat(DecimalMath.ln(new BigDecimal(2)).subtract(new BigDecimal("0.6931471805599453094172321214581765")).abs())
                .isLessThan(TOLERANCE);
        assertThat(DecimalMath.exp(BigDecimal.ONE).subtract(new BigDecimal("2.718281828459045235360287471352662")).abs())
                .isLessThan(TOLERANCE);
    }

    // O caminho fracionário (exp/ln) tem de concordar com a potência inteira exata onde as duas se aplicam.
    @ParameterizedTest
    @CsvSource({"1.025, 1", "1.025, 3", "1.035, 2", "1.035, 12", "1.025, 120"})
    void expOfLnAgreesWithExactIntegerPower(String base, int months) {
        BigDecimal x = new BigDecimal(base);

        BigDecimal viaExpLn = DecimalMath.exp(BigDecimal.valueOf(months).multiply(DecimalMath.ln(x), MathContext.DECIMAL128));
        BigDecimal exact = x.pow(months, MathContext.DECIMAL128);

        assertThat(viaExpLn.subtract(exact).abs()).isLessThan(TOLERANCE.multiply(exact));
    }
}
