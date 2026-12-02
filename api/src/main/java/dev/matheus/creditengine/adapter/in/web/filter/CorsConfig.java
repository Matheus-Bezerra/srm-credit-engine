package dev.matheus.creditengine.adapter.in.web.filter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.matheus.creditengine.adapter.in.web.api.SettlementApi;

/**
 * O painel roda em outra origem (Next.js) e chama a API direto do navegador. Só essa origem é liberada (SPEC: "CORS
 * restrito à origem do frontend"); ela vem de variável de ambiente para mudar por ambiente sem rebuild.
 *
 * <p>Sem credenciais (não há login nem cookie). Os headers expostos são os que o painel precisa ler: {@code Location}
 * do recurso criado, {@code Idempotent-Replayed} para saber que o retry devolveu a liquidação original, e o
 * correlationId para o operador citar num chamado. Fica neste pacote para reaproveitar o nome do header do filtro.
 */
@Configuration(proxyBeanMethods = false)
class CorsConfig implements WebMvcConfigurer {

    private final String allowedOrigin;

    CorsConfig(@Value("${web.cors.allowed-origin}") String allowedOrigin) {
        this.allowedOrigin = allowedOrigin;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(allowedOrigin)
                .allowedMethods("GET", "POST")
                .allowedHeaders("Content-Type", SettlementApi.IDEMPOTENCY_KEY, CorrelationIdFilter.HEADER)
                .exposedHeaders("Location", SettlementApi.IDEMPOTENT_REPLAYED, CorrelationIdFilter.HEADER)
                .allowCredentials(false)
                .maxAge(3600);
    }
}
