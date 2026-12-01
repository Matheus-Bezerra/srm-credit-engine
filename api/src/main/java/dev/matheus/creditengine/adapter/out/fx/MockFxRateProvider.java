package dev.matheus.creditengine.adapter.out.fx;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

import dev.matheus.creditengine.application.port.out.fx.FxProviderUnavailableException;
import dev.matheus.creditengine.application.port.out.fx.FxRateProvider;
import dev.matheus.creditengine.application.port.out.fx.ProvidedRate;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.fx.FxRateSource;

/**
 * Provedor de câmbio simulado. Publica uma cotação USD/BRL por janela de 15 min, com vigência no início da janela,
 * como um feed real que atualiza periodicamente. A taxa é determinística por janela (em torno de 5,43): a mesma
 * janela sempre devolve o mesmo valor, o que deixa os testes reproduzíveis e faz a gravação idempotente.
 *
 * <p>Não é bean sozinho: só é usado decorado pelo {@link ResilientFxRateProvider}.
 */
public class MockFxRateProvider implements FxRateProvider {

    static final Duration WINDOW = Duration.ofMinutes(15);
    private static final BigDecimal CENTER = new BigDecimal("5.4300");
    // Constante de Knuth para espalhar o índice da janela; dá variação "aleatória" mas repetível.
    private static final long SPREAD_MULTIPLIER = 2_654_435_761L;

    private final MockFxRateProperties properties;
    private final Clock clock;

    public MockFxRateProvider(MockFxRateProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public ProvidedRate fetchRate(Currency base, Currency quote) {
        if (base != Currency.USD || quote != Currency.BRL) {
            throw new IllegalArgumentException("O provedor simulado só publica USD/BRL, não " + base + "/" + quote);
        }
        simulateLatency();
        if (properties.failureRate() > 0 && ThreadLocalRandom.current().nextDouble() < properties.failureRate()) {
            throw new FxProviderUnavailableException("Provedor de câmbio simulado respondeu com erro");
        }

        long windowSeconds = WINDOW.toSeconds();
        long windowIndex = Math.floorDiv(clock.instant().getEpochSecond(), windowSeconds);
        Instant validFrom = Instant.ofEpochSecond(windowIndex * windowSeconds);
        // Variação de -0,0500 a +0,0500 em passos de 0,001, inteira até o BigDecimal: nada de double na taxa.
        long variationThousandths = Math.floorMod(windowIndex * SPREAD_MULTIPLIER, 101L) - 50;
        BigDecimal rate = CENTER.add(BigDecimal.valueOf(variationThousandths, 3));

        return new ProvidedRate(new ExchangeRate(Currency.USD, Currency.BRL, rate), validFrom, FxRateSource.MOCK);
    }

    private void simulateLatency() {
        if (properties.latency().isZero()) {
            return;
        }
        try {
            Thread.sleep(properties.latency());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FxProviderUnavailableException("Chamada ao provedor de câmbio interrompida", e);
        }
    }
}
