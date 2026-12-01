package dev.matheus.creditengine;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.matheus.creditengine.application.port.out.fx.FxProviderUnavailableException;
import dev.matheus.creditengine.application.port.out.fx.FxRateProvider;

/**
 * Base dos testes de API: aplicação inteira contra um Postgres real, com relógio fixo e provedor de câmbio sob
 * controle do teste. Todas as subclasses compartilham o mesmo contexto (e o mesmo container).
 *
 * <p>O provedor começa fora do ar em todo teste: assim a cotação usada é sempre a que o teste gravou, e o caminho
 * de fallback (SPEC P8) é exercitado de ponta a ponta.
 */
@Import({TestcontainersConfiguration.class, ApiIntegrationTest.FixedClockConfig.class})
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
// O job de câmbio mexeria na tabela no meio dos testes; só o FxRateRefreshJobWiringTest o liga.
@TestPropertySource(properties = "fx.scheduler.enabled=false")
public abstract class ApiIntegrationTest {

    /** 12h em São Paulo: a data da liquidação é a mesma em UTC e no fuso da mesa. */
    protected static final Instant NOW = Instant.parse("2026-01-15T15:00:00Z");
    protected static final LocalDate TODAY = LocalDate.of(2026, 1, 15);

    @Autowired
    protected RestTestClient http;

    @Autowired
    protected JdbcClient jdbc;

    @MockitoBean
    protected FxRateProvider fxRateProvider;

    @BeforeEach
    void resetFxState() {
        jdbc.sql("DELETE FROM fx_rates").update();
        when(fxRateProvider.fetchRate(any(), any())).thenThrow(new FxProviderUnavailableException("fora do ar"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfig {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
