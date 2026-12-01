package dev.matheus.creditengine.application.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class InstantsTest {

    @Test
    void microsTruncatesNanosecondsInsteadOfRounding() {
        // 999 ns arredondariam para cima (…123457); o banco guardaria um instante diferente do truncado.
        Instant withNanos = Instant.parse("2026-01-15T12:00:00.123456999Z");

        assertThat(Instants.micros(withNanos)).isEqualTo(Instant.parse("2026-01-15T12:00:00.123456Z"));
    }

    @Test
    void nowReadsTheInjectedClockAlreadyInDatabasePrecision() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-15T12:00:00.123456789Z"), ZoneOffset.UTC);

        assertThat(Instants.now(clock)).isEqualTo(Instant.parse("2026-01-15T12:00:00.123456Z"));
    }

    @Test
    void microsKeepsAnInstantThatIsAlreadyInMicroseconds() {
        Instant instant = Instant.parse("2026-01-15T12:00:00.123456Z");

        assertThat(Instants.micros(instant)).isEqualTo(instant);
    }
}
