package dev.matheus.creditengine.application.service.fx;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import dev.matheus.creditengine.application.shared.Instants;
import dev.matheus.creditengine.application.port.out.fx.FxProviderUnavailableException;
import dev.matheus.creditengine.application.port.out.fx.FxRateProvider;
import dev.matheus.creditengine.application.port.out.fx.ProvidedRate;
import dev.matheus.creditengine.application.port.out.persistence.FxRateRepository;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.ExchangeRate;
import dev.matheus.creditengine.domain.fx.FxQuote;
import dev.matheus.creditengine.domain.fx.FxRateSource;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Decide qual cotação vale agora (SPEC P6 a P8).
 *
 * <p>Sem {@code @Transactional} de propósito: a busca da cotação acontece antes da transação de liquidação, para
 * nenhuma transação ficar aberta esperando rede. Cada gravação de cotação se confirma sozinha.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FxRateService {

    private final FxRateProvider provider;
    private final FxRateRepository repository;
    private final FxRateSettings settings;
    private final Clock clock;

    /**
     * Cotação vigente do par. Se a gravada mais recente tem menos que o intervalo de atualização, é usada direto.
     * Senão, consulta o provedor e grava o que ele publicou (uma linha por publicação); depois vale a de maior
     * vigência, que pode ser uma manual mais recente. Se o provedor falhar, a última gravada serve, desde que esteja
     * dentro da janela de validade.
     *
     * @throws FxRateUnavailableException se não houver cotação dentro da janela
     */
    public FxQuote currentRate(Currency base, Currency quote) {
        requireSupportedPair(base, quote);
        Instant now = Instants.now(clock);
        Optional<FxQuote> stored = repository.findCurrent(base, quote, now);
        if (stored.isPresent() && stored.get().isFreshAt(now, settings.refreshInterval())) {
            return stored.get();
        }

        boolean providerFailed = false;
        try {
            ProvidedRate provided = provider.fetchRate(base, quote);
            repository.saveIfAbsent(new FxQuote(UUID.randomUUID(), provided.rate(),
                    Instants.micros(provided.validFrom()), provided.source()));
            stored = repository.findCurrent(base, quote, now);
        } catch (FxProviderUnavailableException e) {
            providerFailed = true;
            log.warn("Provedor de câmbio indisponível; tentando a última cotação gravada de {}/{}: {}",
                    base, quote, e.getMessage());
        }

        if (stored.isPresent() && stored.get().isFreshAt(now, settings.maxAge())) {
            return stored.get();
        }
        String reason = providerFailed ? "o provedor de câmbio está indisponível e " : "";
        String lastRate = stored.map(q -> "a última cotação é de " + SettlementCalendar.format(q.validFrom()))
                .orElse("não há cotação gravada");
        throw new FxRateUnavailableException("Sem cotação " + base + "/" + quote + " válida: " + reason + lastRate
                + " (validade de " + settings.maxAge().toHours() + " h). Informe uma cotação manual ou tente mais tarde");
    }

    /**
     * Registra uma cotação informada pelo operador. Vigência futura é recusada: a cotação "vigente" é a de maior
     * vigência até agora, e uma cotação agendada ficaria invisível até lá sem ninguém perceber.
     *
     * @param validFrom início da vigência; {@code null} = agora
     */
    public FxQuote registerManual(Currency base, Currency quote, BigDecimal rate, Instant validFrom) {
        requireSupportedPair(base, quote);
        if (rate.signum() <= 0) {
            throw new InvalidFxRateException("A cotação deve ser positiva");
        }
        Instant now = Instants.now(clock);
        Instant effectiveFrom = validFrom == null ? now : Instants.micros(validFrom);
        if (effectiveFrom.isAfter(now)) {
            throw new InvalidFxRateException("A vigência da cotação não pode estar no futuro: " + SettlementCalendar.format(effectiveFrom));
        }
        FxQuote fxQuote = new FxQuote(UUID.randomUUID(), new ExchangeRate(base, quote, rate), effectiveFrom,
                FxRateSource.MANUAL);
        if (!repository.saveIfAbsent(fxQuote)) {
            throw new DuplicateFxRateException(base, quote, effectiveFrom);
        }
        log.info("Cotação manual registrada: {}/{} {} a partir de {}", base, quote, rate.toPlainString(), effectiveFrom);
        return fxQuote;
    }

    /** Só USD/BRL é operado (SPEC P13): o título é sempre em BRL e o pagamento, em BRL ou USD. */
    private static void requireSupportedPair(Currency base, Currency quote) {
        if (base != Currency.USD || quote != Currency.BRL) {
            throw new InvalidFxRateException("Par de moedas não operado: " + base + "/" + quote + " (só USD/BRL)");
        }
    }
}
