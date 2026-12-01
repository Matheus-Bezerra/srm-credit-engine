package dev.matheus.creditengine.adapter.in.web.filter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Dá a cada requisição um {@code correlationId}, presente em todas as linhas de log dela (via MDC) e devolvido no
 * header {@value #HEADER}. Se o chamador mandar o header, o valor é reaproveitado, para ligar o log do cliente ao
 * nosso; mas só se for um UUID. Qualquer outra coisa seria texto livre do cliente entrando no log (injeção de linhas
 * falsas, valores enormes), então é descartada e substituída por um UUID novo.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class CorrelationIdFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Correlation-Id";
    static final String MDC_KEY = "correlationId";

    private static final Pattern UUID_FORMAT = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String sent = request.getHeader(HEADER);
        String correlationId = sent != null && UUID_FORMAT.matcher(sent).matches()
                ? sent.toLowerCase()
                : UUID.randomUUID().toString();
        MDC.put(MDC_KEY, correlationId);
        response.setHeader(HEADER, correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            // A thread volta ao pool do Tomcat: sem limpar, a próxima requisição herdaria este id.
            MDC.remove(MDC_KEY);
        }
    }
}
