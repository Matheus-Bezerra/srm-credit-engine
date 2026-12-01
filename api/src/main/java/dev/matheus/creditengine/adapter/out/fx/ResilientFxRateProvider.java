package dev.matheus.creditengine.adapter.out.fx;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;

import dev.matheus.creditengine.application.port.out.fx.FxProviderUnavailableException;
import dev.matheus.creditengine.application.port.out.fx.FxRateProvider;
import dev.matheus.creditengine.application.port.out.fx.ProvidedRate;
import dev.matheus.creditengine.domain.Currency;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.timelimiter.TimeLimiter;

/**
 * Envolve um provedor com timeout, circuit breaker e retry, nesta ordem de dentro para fora:
 * {@code Retry(CircuitBreaker(TimeLimiter(chamada)))}.
 *
 * <ul>
 *   <li><b>TimeLimiter</b> por dentro: cada tentativa tem seu próprio limite de tempo.</li>
 *   <li><b>CircuitBreaker</b> conta cada tentativa. Aberto, recusa na hora ({@link CallNotPermittedException}) sem
 *       chamar o provedor, e o retry não insiste (só repete falha de provedor e timeout).</li>
 *   <li><b>Retry</b> por fora: absorve uma falha passageira sem o operador perceber.</li>
 * </ul>
 *
 * Decorado em código, não com anotações: a ordem fica visível aqui e o teste exercita exatamente esta composição.
 * Toda falha sai como {@link FxProviderUnavailableException}, a única que a aplicação conhece.
 */
public class ResilientFxRateProvider implements FxRateProvider, AutoCloseable {

    private final FxRateProvider delegate;
    private final TimeLimiter timeLimiter;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;
    // Threads virtuais: uma chamada presa no provedor não prende uma thread de plataforma do Tomcat.
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public ResilientFxRateProvider(FxRateProvider delegate, TimeLimiter timeLimiter, CircuitBreaker circuitBreaker,
                                   Retry retry) {
        this.delegate = delegate;
        this.timeLimiter = timeLimiter;
        this.circuitBreaker = circuitBreaker;
        this.retry = retry;
    }

    @Override
    public ProvidedRate fetchRate(Currency base, Currency quote) {
        Callable<ProvidedRate> timed = timeLimiter.decorateFutureSupplier(
                () -> CompletableFuture.supplyAsync(() -> delegate.fetchRate(base, quote), executor));
        Callable<ProvidedRate> guarded = CircuitBreaker.decorateCallable(circuitBreaker, timed);
        Callable<ProvidedRate> call = Retry.decorateCallable(retry, guarded);
        try {
            return call.call();
        } catch (FxProviderUnavailableException e) {
            throw e;
        } catch (CallNotPermittedException e) {
            throw new FxProviderUnavailableException(
                    "Circuito do provedor de câmbio aberto após falhas seguidas; nova tentativa em instantes", e);
        } catch (TimeoutException e) {
            throw new FxProviderUnavailableException("O provedor de câmbio não respondeu em "
                    + timeLimiter.getTimeLimiterConfig().getTimeoutDuration().toMillis() + " ms", e);
        } catch (RuntimeException e) {
            // Erro de programação (ex.: par não suportado) não é indisponibilidade: sobe como está, vira 500.
            throw e;
        } catch (Exception e) {
            throw new FxProviderUnavailableException("Falha ao consultar o provedor de câmbio", e);
        }
    }

    @Override
    public void close() {
        executor.close();
    }
}
