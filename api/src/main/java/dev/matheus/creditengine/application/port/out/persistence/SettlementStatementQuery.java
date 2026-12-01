package dev.matheus.creditengine.application.port.out.persistence;

import java.time.Instant;
import java.util.UUID;

import dev.matheus.creditengine.application.shared.PageResult;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.settlement.Settlement;

/**
 * Leitura do extrato de liquidações. É relatório, não regra: o controller chama esta porta direto, sem service no
 * meio (o atalho de duas camadas que o enunciado permite para relatórios), e o adapter usa SQL nativo. Devolve a
 * mesma {@link Settlement} da consulta por id: a coleção e o item têm o mesmo formato na API.
 */
public interface SettlementStatementQuery {

    /** Mais recentes primeiro ({@code settled_at} e, no empate, o id). */
    PageResult<Settlement> find(Filter filter, int page, int size);

    /**
     * Todos os campos são opcionais ({@code null} = sem filtro).
     *
     * @param from        início do período, inclusivo
     * @param toExclusive fim do período, exclusivo (o começo do dia seguinte ao último dia pedido)
     */
    record Filter(Instant from, Instant toExclusive, UUID assignorId, Currency currency) {
    }
}
