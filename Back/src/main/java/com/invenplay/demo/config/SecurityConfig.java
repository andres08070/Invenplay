package com.invenplay.demo.config;

import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Seguridad de la API: sesión HTTP en servidor, CSRF con cookie/header,
 * CORS restringido y autorización por rol.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * Orígenes permitidos para el frontend. Se configuran en
     * application.properties (app.cors.allowed-origins) o con la variable
     * de entorno CORS_ALLOWED_ORIGINS, separados por coma. Nunca se acepta
     * el comodín.
     */
    private final List<String> allowedOrigins;
    private final boolean cookieSecure;
    private final String cookieSameSite;

    public SecurityConfig(
            @Value("${app.cors.allowed-origins}") String allowedOrigins,
            @Value("${server.servlet.session.cookie.secure:false}") boolean cookieSecure,
            @Value("${server.servlet.session.cookie.same-site:Lax}") String cookieSameSite) {

        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();

        if (this.allowedOrigins.isEmpty()) {
            throw new IllegalStateException(
                    "Debes configurar al menos un origen permitido en CORS_ALLOWED_ORIGINS");
        }
        if (this.allowedOrigins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalStateException(
                    "CORS no admite comodines cuando se envían credenciales");
        }

        this.cookieSecure = cookieSecure;
        this.cookieSameSite = cookieSameSite;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            HttpSessionSecurityContextRepository repositorioContexto,
            SesionServicio sesionServicio,
            SessionRegistry registroSesiones,
            MensajeErroresApi errores) throws Exception {

        CookieCsrfTokenRepository repositorioCsrf =
                CookieCsrfTokenRepository.withHttpOnlyFalse();
        repositorioCsrf.setCookieCustomizer(cookie -> cookie
                .path("/")
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .httpOnly(false));

        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            .csrf(csrf -> csrf
                .csrfTokenRepository(repositorioCsrf)
                .csrfTokenRequestHandler(new ManejadorTokenCsrfSpa()))

            // La sesión se guarda explícitamente al iniciar sesión y cuando
            // el filtro detecta un cambio de rol/empresa/estado.
            .securityContext(contexto -> contexto
                .securityContextRepository(repositorioContexto)
                .requireExplicitSave(true))

            .sessionManagement(sesion -> sesion
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .sessionFixation(fijacion -> fijacion.changeSessionId()))

            .exceptionHandling(excepciones -> excepciones
                .authenticationEntryPoint(errores)
                .accessDeniedHandler(errores))

            // El logout lo implementa /api/auth/logout para invalidar la
            // sesión del servidor y borrar la cookie.
            .logout(AbstractHttpConfigurer::disable)

            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                // Rutas públicas mínimas para iniciar sesión y recuperar la
                // contraseña.
                .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/auth/login",
                        "/api/auth/registro",
                        "/api/auth/recuperar",
                        "/api/auth/restablecer").permitAll()

                // Solo el administrador puede gestionar usuarios.
                .requestMatchers("/api/admin/**").hasRole("Administrador")

                // El panel propio de la empresa (empleados) es solo para ella.
                .requestMatchers("/api/empresa/**").hasRole("Empresa")

                // Datos operativos y de perfil: cualquier sesión válida.
                .requestMatchers(
                        "/api/auth/**",
                        "/api/inventario/**",
                        "/api/ventas/**",
                        "/api/reportes/**",
                        "/api/productos/**",
                        "/api/categorias",
                        "/api/unidades").authenticated()

                .requestMatchers("/error").permitAll()
                .anyRequest().denyAll())

            .addFilterAfter(new SesionUsuarioFilter(sesionServicio, registroSesiones),
                    SecurityContextHolderFilter.class)
            .addFilterAfter(new CsrfCookieFilter(repositorioCsrf),
                    CsrfFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(allowedOrigins);

        config.setAllowedMethods(List.of(
                "GET",
                "POST",
                "PUT",
                "PATCH",
                "DELETE",
                "OPTIONS"
        ));

        config.setAllowedHeaders(List.of(
                "Accept",
                "Content-Type",
                "Origin",
                "X-Requested-With",
                "X-XSRF-TOKEN",
                "Authorization"
        ));

        // El frontend necesita leer el nombre del PDF al descargar reportes.
        config.setExposedHeaders(List.of("Content-Disposition"));

        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", config);

        return source;
    }
}
