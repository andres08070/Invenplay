package com.invenplay.demo.config;

import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.session.HttpSessionEventPublisher;

/**
 * Repositorio de contexto compartido entre el arranque de sesión y el
 * filtro que la refresca en cada petición, y registro de sesiones activas
 * para permitir una sola sesión por cuenta.
 */
@Configuration
public class SesionConfig {

    @Bean
    public HttpSessionSecurityContextRepository securityContextRepository() {
        HttpSessionSecurityContextRepository repositorio =
                new HttpSessionSecurityContextRepository();
        repositorio.setAllowSessionCreation(true);
        repositorio.setDisableUrlRewriting(true);
        return repositorio;
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    /**
     * Escucha la destrucción de sesiones (cierre, caducidad) para que el
     * registro de sesiones activas se limpie solo.
     */
    @Bean
    public ServletListenerRegistrationBean<HttpSessionEventPublisher>
            httpSessionEventPublisher() {
        return new ServletListenerRegistrationBean<>(new HttpSessionEventPublisher());
    }
}
