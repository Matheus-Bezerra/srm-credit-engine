package dev.matheus.creditengine.adapter.in.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import dev.matheus.creditengine.application.service.fx.FxRateService;
import dev.matheus.creditengine.application.service.fx.FxRateUnavailableException;
import dev.matheus.creditengine.domain.Currency;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Mantém a cotação USD/BRL atualizada mesmo sem ninguém simulando: sem isto, a primeira simulação depois de um
 * tempo parado pagaria a latência do provedor, e uma queda de madrugada só apareceria como 503 de manhã.
 *
 * <p>Reaproveita o {@link FxRateService#currentRate}, com a mesma regra de sempre (cotação recente é usada sem
 * chamar o provedor; falha cai no fallback). O caminho sob demanda continua existindo: se o job atrasar ou falhar,
 * nada muda para o operador. Com várias instâncias, todas gravam a mesma janela e o
 * {@code ON CONFLICT DO NOTHING} mantém uma só linha.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "fx.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class FxRateRefreshJob {

    private final FxRateService fxRateService;

    @Scheduled(fixedRateString = "${fx.scheduler.interval}", initialDelayString = "${fx.scheduler.initial-delay}")
    public void refresh() {
        try {
            fxRateService.currentRate(Currency.USD, Currency.BRL);
            log.debug("Cotação USD/BRL atualizada pelo job agendado");
        } catch (FxRateUnavailableException e) {
            // Não é erro do job: o provedor está fora e não há cotação dentro da janela. O próximo ciclo tenta de novo.
            log.warn("Atualização agendada do câmbio sem cotação válida: {}", e.getMessage());
        }
    }
}
