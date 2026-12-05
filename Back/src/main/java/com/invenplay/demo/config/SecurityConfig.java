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
            SesionActividadServicio actividad,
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
                .csrfTokenRequestHandler(new ManejadorTokenCsrfSpa())
                // El webhook de Wompi no trae sesión ni token: se autentica
                // con la firma SHA-256 del evento (ver WompiServicio).
                .ignoringRequestMatchers("/api/pagos/wompi/eventos"))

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

            // La aplicación no usa formulario de login ni autenticación
            // básica: el acceso se hace por /api/auth/login.
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)

            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                // Rutas públicas mínimas para iniciar sesión.
                .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/auth/login").permitAll()

                // Planes de suscripción de la página de inicio: solo lectura
                // y solo los activos, sin datos de empresas ni de pagos.
                .requestMatchers(HttpMethod.GET, "/api/planes").permitAll()

                // Registro público de cuentas de empresa. Está limitado por
                // IP en Controlador_Registro y solo crea rol Empresa.
                .requestMatchers(HttpMethod.POST, "/api/registro").permitAll()

                // Recuperación de contraseña: público y limitado por IP.
                .requestMatchers(HttpMethod.POST, "/api/recuperacion/**").permitAll()

                // Páginas públicas: inicio informativo, login, contacto y
                // documentos legales. Los nombres .html antiguos solo redirigen
                // a la ruta limpia; el archivo no se sirve desde el disco.
                .requestMatchers(HttpMethod.GET,
                        "/", "/inicio",
                        "/contacto", "/terminos", "/privacidad", "/cookies",
                        "/registro", "/recuperar",
                        "/index.html", "/Index.html",
                        "/Inicio.html", "/inicio.html",
                        "/Contacto.html", "/contacto.html",
                        "/Terminos.html", "/terminos.html",
                        "/Privacidad.html", "/privacidad.html",
                        "/Cookies.html", "/cookies.html",
                        "/Registro.html", "/registro.html",
                        "/Recuperar.html", "/recuperar.html",
                        "/Dashboar-inicio.html", "/dashboar-inicio.html",
                        "/Dashboar-empresa.html", "/dashboar-empresa.html",
                        "/Dashboard-admin.html", "/dashboard-admin.html").permitAll()

                // Paneles privados: la autorización se hace en el servidor
                // antes de entregar el HTML, no después con JavaScript.
                // El administrador solo usa /administracion: no necesita
                // ventas ni inventario.
                .requestMatchers(HttpMethod.GET, "/dashboard")
                        .hasAnyRole("Empleado", "Vendedor")
                .requestMatchers(HttpMethod.GET, "/empresa")
                        .hasRole("Empresa")
                .requestMatchers(HttpMethod.GET, "/administracion")
                        .hasRole("Administrador")

                // Solo el administrador puede gestionar usuarios.
                .requestMatchers("/api/admin/**").hasRole("Administrador")

                // El aviso de pago de Wompi llega sin sesión: lo autentica la
                // firma del evento, no una cookie.
                .requestMatchers(HttpMethod.POST, "/api/pagos/wompi/eventos")
                        .permitAll()

                // Comprar días es exclusivo de la cuenta de empresa. Un
                // empleado o vendedor hereda la suscripción, no la paga.
                // Esta ruta NO pasa por el interceptor de suscripción: una
                // empresa vencida tiene que poder renovar.
                .requestMatchers("/api/pagos/**").hasRole("Empresa")

                // El panel propio de la empresa (empleados) es solo para ella.
                .requestMatchers("/api/empresa/**").hasRole("Empresa")

                // Solo el empleado (el local que administra el inventario)
                // puede registrar, reponer, restar o eliminar productos. El
                // vendedor recibe 403 aunque intente llamar la API a mano.
                .requestMatchers(HttpMethod.POST, "/api/inventario/**")
                        .hasRole("Empleado")

                // Caja: la empresa consulta la de sus locales y el empleado
                // la suya. El vendedor no tiene caja propia.
                .requestMatchers("/api/caja/**")
                        .hasAnyRole("Empresa", "Empleado")

                // Fiados: la empresa, el empleado y el vendedor (solo los
                // suyos). El administrador no opera ventas.
                .requestMatchers("/api/fiados/**")
                        .hasAnyRole("Empresa", "Empleado", "Vendedor")

                // Datos operativos y de perfil: cualquier sesión válida.
                .requestMatchers(
                        "/api/auth/**",
                        "/api/inventario/**",
                        "/api/imagenes/**",
                        "/api/ventas/**",
                        "/api/reportes/**",
                        "/api/productos/**",
                        "/api/categorias",
                        "/api/unidades").authenticated()

                .requestMatchers("/error").permitAll()
                .anyRequest().denyAll())

            .addFilterAfter(new SesionUsuarioFilter(
                            sesionServicio, registroSesiones, actividad),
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
