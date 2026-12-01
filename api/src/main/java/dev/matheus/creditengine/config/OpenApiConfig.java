package dev.matheus.creditengine.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    @Bean
    OpenAPI openApi() {
        return new OpenAPI().info(new Info()
                .title("SRM Credit Engine")
                .version("1.0")
                .description("""
                        Precificação e liquidação de recebíveis (duplicatas e cheques) com pagamento em BRL ou USD.

                        Convenções: valores monetários e taxas trafegam como **string decimal** ("92859.94"), \
                        nunca como número, para não virarem ponto flutuante no cliente. Taxas são frações mensais \
                        ("0.01" = 1% a.m.). Horários no fuso de Brasília (America/Sao_Paulo), em ISO-8601 sem offset (ex.: 2026-11-30T22:23:07), na resposta e na entrada. Erros seguem o RFC 9457 \
                        (application/problem+json)."""));
    }
}
