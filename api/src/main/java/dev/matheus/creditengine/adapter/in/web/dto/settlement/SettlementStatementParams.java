package dev.matheus.creditengine.adapter.in.web.dto.settlement;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.format.annotation.DateTimeFormat;

import dev.matheus.creditengine.application.port.out.persistence.SettlementStatementQuery.Filter;
import dev.matheus.creditengine.domain.Currency;
import dev.matheus.creditengine.domain.pricing.SettlementCalendar;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Filtros e página do extrato, vindos da query string. Todos os filtros são opcionais. O período é de datas de
 * Brasília, inclusivas nas duas pontas: o mesmo "dia" que o operador vê na tela e que conta o prazo (D+0).
 */
public record SettlementStatementParams(
        @Schema(description = "Primeiro dia do período (horário de Brasília), inclusivo", example = "2026-01-01")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate from,

        @Schema(description = "Último dia do período (horário de Brasília), inclusivo", example = "2026-01-31")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate to,

        @Schema(description = "Filtra pelo cedente; um cedente inexistente devolve a página vazia")
        UUID assignorId,

        @Schema(description = "Filtra pela moeda de pagamento", example = "USD")
        Currency currency,

        @Schema(description = "Página, a partir de 0", defaultValue = "0")
        @Min(value = 0, message = "deve ser maior ou igual a 0")
        Integer page,

        @Schema(description = "Itens por página, de 1 a 100", defaultValue = "20")
        @Min(value = 1, message = "deve estar entre 1 e 100")
        @Max(value = 100, message = "deve estar entre 1 e 100")
        Integer size) {

    public SettlementStatementParams {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }

    /** Vira o erro do campo {@code period}: o período inteiro está errado, não uma das datas. */
    @AssertTrue(message = "a data final (to) deve ser igual ou posterior à inicial (from)")
    @Schema(hidden = true)
    public boolean isPeriod() {
        return from == null || to == null || !from.isAfter(to);
    }

    /** O período de datas vira o intervalo semiaberto de instantes [from 00:00, to+1 00:00) em Brasília. */
    public Filter toFilter() {
        return new Filter(
                from == null ? null : SettlementCalendar.startOfDay(from),
                to == null ? null : SettlementCalendar.startOfDay(to.plusDays(1)),
                assignorId,
                currency);
    }
}
