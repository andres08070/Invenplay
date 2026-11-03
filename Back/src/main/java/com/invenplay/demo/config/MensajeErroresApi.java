package com.invenplay.demo.config;

import tools.jackson.databind.json.JsonMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.stereotype.Component;

/**
 * Respuestas JSON homogéneas para 401 y 403. El frontend las usa para
 * redirigir al login o mostrar el mensaje adecuado sin recibir una página
 * HTML de error.
 */
@Component
public class MensajeErroresApi implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper objectMapper;

    public MensajeErroresApi(JsonMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException ex) throws IOException {
        escribir(response, HttpServletResponse.SC_UNAUTHORIZED,
                "Debes iniciar sesión para continuar", "NO_AUTENTICADO");
    }

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException ex) throws IOException {

        if (ex instanceof InvalidCsrfTokenException
                || ex instanceof MissingCsrfTokenException) {
            escribir(response, HttpServletResponse.SC_FORBIDDEN,
                    "Token CSRF inválido o ausente. Recarga la página e inténtalo de nuevo",
                    "CSRF_INVALIDO");
            return;
        }

        escribir(response, HttpServletResponse.SC_FORBIDDEN,
                "No tienes permisos para realizar esta acción", "ACCESO_DENEGADO");
    }

    private void escribir(HttpServletResponse response,
                          int estado,
                          String mensaje,
                          String codigo) throws IOException {

        if (response.isCommitted()) {
            return;
        }

        response.setStatus(estado);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("success", false);
        cuerpo.put("message", mensaje);
        cuerpo.put("codigo", codigo);

        objectMapper.writeValue(response.getWriter(), cuerpo);
    }
}
