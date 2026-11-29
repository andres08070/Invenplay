package com.invenplay.demo.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registra la validación de suscripción solo sobre los endpoints de datos
 * operativos. Login, perfil y consulta de suscripción no se bloquean.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final SuscripcionInterceptor suscripcionInterceptor;

    public WebConfig(SuscripcionInterceptor suscripcionInterceptor) {
        this.suscripcionInterceptor = suscripcionInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(suscripcionInterceptor)
                .addPathPatterns(
                        "/api/inventario/**",
                        "/api/ventas/**",
                        "/api/reportes/**",
                        "/api/productos/**",
                        "/api/caja/**",
                        "/api/fiados/**");
    }
}
