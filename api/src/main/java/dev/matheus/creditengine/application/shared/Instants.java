package dev.matheus.creditengine.application.shared;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * O Java guarda instantes com nanossegundos e o Postgres ({@code timestamptz}) com microssegundos. Sem truncar, o
 * instante que gravamos pode diferir do que lemos de volta, e uma comparação como "vigência <= agora" falha por
 * frações. Todo instante que vai ser gravado ou comparado com o banco passa por aqui, inclusive os que vêm de fora
 * (um horário informado pelo operador pode trazer nanossegundos).
 *
 * <p>Fica na aplicação, e não no domínio: a precisão do banco não é regra de negócio. O domínio nunca lê o relógio;
 * recebe o instante por parâmetro, e quem pergunta "que horas são" é a aplicação, por aqui.
 */
public final class Instants {

    private Instants() {
    }

    /** O "agora" do relógio injetado, já na precisão do banco. Os testes passam um relógio fixo. */
    public static Instant now(Clock clock) {
        return micros(clock.instant());
    }

    /** Trunca (não arredonda) para microssegundos, a precisão do banco. */
    public static Instant micros(Instant instant) {
        return instant.truncatedTo(ChronoUnit.MICROS);
    }
}
