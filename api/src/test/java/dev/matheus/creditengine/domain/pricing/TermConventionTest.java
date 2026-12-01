package dev.matheus.creditengine.domain.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import dev.matheus.creditengine.domain.exception.NonPositiveTermException;

class TermConventionTest {

    private final TermConvention convention = TermConvention.ACTUAL_OVER_30;

    @Test
    void countsCalendarDaysSoFebruaryLengthChangesTheTerm() {
        // Mesmas datas de calendário, anos diferentes: em 2028 (bissexto) fevereiro tem um dia a mais.
        Term leap = convention.termBetween(LocalDate.of(2028, 2, 1), LocalDate.of(2028, 3, 2));
        Term common = convention.termBetween(LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 2));

        assertThat(leap.days()).isEqualTo(30);
        assertThat(leap.isWholeMonths()).isTrue();
        assertThat(common.days()).isEqualTo(29);
        assertThat(common.isWholeMonths()).isFalse();
    }

    @Test
    void expressesFractionalTermInCommercialMonths() {
        Term term = convention.termBetween(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 3, 1));

        assertThat(term.days()).isEqualTo(45);
        assertThat(term.months()).isEqualByComparingTo(new BigDecimal("1.5"));
    }

    @Test
    void rejectsDueDateOnOrBeforeSettlementDate() {
        LocalDate today = LocalDate.of(2026, 1, 15);

        assertThatThrownBy(() -> convention.termBetween(today, today))
                .isInstanceOf(NonPositiveTermException.class);
        assertThatThrownBy(() -> convention.termBetween(today, today.minusDays(1)))
                .isInstanceOf(NonPositiveTermException.class);
    }
}
