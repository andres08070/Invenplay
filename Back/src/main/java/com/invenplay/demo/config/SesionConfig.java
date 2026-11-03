package com.invenplay.demo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/**
 * Repositorio de contexto compartido entre el arranque de sesión y el
 * filtro que la refresca en cada petición.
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
}
