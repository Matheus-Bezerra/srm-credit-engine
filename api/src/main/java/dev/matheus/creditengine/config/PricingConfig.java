package dev.matheus.creditengine.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.matheus.creditengine.domain.pricing.ChequePreDatadoPricingStrategy;
import dev.matheus.creditengine.domain.pricing.DuplicataMercantilPricingStrategy;
import dev.matheus.creditengine.domain.pricing.PricingEngine;
import dev.matheus.creditengine.domain.pricing.TermConvention;

/**
 * O motor é Java puro (sem Spring no domínio); aqui ele vira bean. Se faltar strategy para algum tipo, o construtor
 * do {@link PricingEngine} falha e a aplicação nem sobe.
 */
@Configuration(proxyBeanMethods = false)
class PricingConfig {

    @Bean
    PricingEngine pricingEngine() {
        return new PricingEngine(
                List.of(new DuplicataMercantilPricingStrategy(), new ChequePreDatadoPricingStrategy()),
                TermConvention.ACTUAL_OVER_30);
    }
}
