package dev.matheus.creditengine.adapter.in.scheduler;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import dev.matheus.creditengine.application.service.fx.FxRateService;
import dev.matheus.creditengine.application.service.fx.FxRateUnavailableException;
import dev.matheus.creditengine.domain.Currency;

class FxRateRefreshJobTest {

    private final FxRateService service = mock(FxRateService.class);
    private final FxRateRefreshJob job = new FxRateRefreshJob(service);

    @Test
    void refreshAsksForTheCurrentUsdBrlRate() {
        job.refresh();

        verify(service).currentRate(Currency.USD, Currency.BRL);
    }

    @Test
    void refreshWithoutValidQuoteDoesNotThrowSoTheNextCycleStillRuns() {
        when(service.currentRate(Currency.USD, Currency.BRL)).thenThrow(new FxRateUnavailableException("sem cotação"));

        assertThatCode(job::refresh).doesNotThrowAnyException();
    }
}
