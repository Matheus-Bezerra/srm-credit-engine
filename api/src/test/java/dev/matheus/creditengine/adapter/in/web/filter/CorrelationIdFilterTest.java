package dev.matheus.creditengine.adapter.in.web.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    /** O header vem do cliente e vai para o log: só UUID entra; o resto vira um id novo, e o MDC não vaza. */
    @Test
    void onlyUuidFromTheClientEntersTheLog_andMdcIsClearedAfterwards() throws Exception {
        String forged = "abc\n{\"level\":\"ERROR\",\"message\":\"linha falsa\"}";
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.HEADER, forged);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seenByTheRequest = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> seenByTheRequest.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

        String returned = response.getHeader(CorrelationIdFilter.HEADER);
        assertThat(UUID.fromString(returned)).isNotNull();
        assertThat(seenByTheRequest.get()).isEqualTo(returned).isNotEqualTo(forged);
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }
}
