package dev.matheus.creditengine.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ClockConfig {

    /**
     * Relógio único da aplicação. Entrega instantes, que não têm fuso: o UTC aqui é só a referência. A data de
     * Brasília (D+0) é calculada por cima, em {@code SettlementCalendar}, e a API converte para Brasília na
     * resposta. Os testes trocam este bean por um relógio fixo.
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
