package dev.matheus.creditengine.domain.pricing;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Fuso da mesa (America/Sao_Paulo). Define o "hoje" que conta o prazo (D+0, SPEC P1) e o horário com que a API
 * recebe e devolve instantes, sempre como data-hora de Brasília e sem offset (ex.: {@code 2026-11-30T22:23:07}).
 * Internamente o relógio e o banco continuam em instantes (o Postgres normaliza o {@code timestamptz} para UTC);
 * só a borda da API converte. Usa {@code ZoneId}, e não um -03:00 fixo, para a conversão acompanhar o horário de
 * verão se ele voltar.
 */
public final class SettlementCalendar {

    public static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private SettlementCalendar() {
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZONE));
    }

    /** O instante como data-hora de Brasília, sem offset (ex.: {@code 2026-11-30T22:23:07}). */
    public static LocalDateTime local(Instant instant) {
        return instant.atZone(ZONE).toLocalDateTime();
    }

    /** O caminho inverso: uma data-hora de Brasília, vinda da API, vira o instante que se grava. */
    public static Instant toInstant(LocalDateTime local) {
        return local.atZone(ZONE).toInstant();
    }

    /**
     * O primeiro instante do dia em Brasília. Usa {@code atStartOfDay(ZONE)}, e não {@code toInstant(meia-noite)}:
     * quando havia horário de verão, a mudança era à meia-noite, e nesse dia o primeiro instante era 01:00.
     */
    public static Instant startOfDay(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }

    private static final DateTimeFormatter DATE_TEXT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_TEXT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    /**
     * O instante no formato do JSON da API (ISO-8601, Brasília, sem offset). {@code LocalDateTime.toString()}
     * omitiria os segundos zerados ("07:00") e o texto não bateria com o que a API devolve.
     */
    public static String format(Instant instant) {
        return DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(local(instant));
    }

    /** A data para mensagens de erro lidas por pessoas, no formato brasileiro (ex.: {@code 30/11/2026}). */
    public static String text(LocalDate date) {
        return DATE_TEXT.format(date);
    }

    /**
     * O instante para mensagens de erro lidas por pessoas, em Brasília e no formato brasileiro
     * (ex.: {@code 30/11/2026 22:23:07}). Mantém os segundos, mesmo zerados, que identificam a vigência da cotação.
     */
    public static String text(Instant instant) {
        return DATE_TIME_TEXT.format(local(instant));
    }
}
