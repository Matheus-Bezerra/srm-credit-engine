package dev.matheus.creditengine.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Liga o suporte a {@code @Scheduled}. Cada job decide por propriedade se existe (ver {@code fx.scheduler.*}). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class SchedulingConfig {
}
