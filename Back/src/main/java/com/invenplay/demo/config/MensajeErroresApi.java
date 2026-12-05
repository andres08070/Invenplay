package com.invenplay.demo.config;

import tools.jackson.databind.json.JsonMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.stereotype.Component;

/**
 * Respuestas homogéneas para 401 y 403.
 *
 * <p>Las peticiones a la API reciben JSON (el frontend lo interpreta). Las
 * navegaciones a páginas reciben una redirección: sin sesión se vuelve al
 * login y, si el rol no corresponde, se lleva al panel correcto. Así nunca
 * se entrega el HTML de un panel a una cuenta que no puede verlo.</p>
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

        if (!esPeticionDeApi(request)) {
            redirigir(request, response, "/inicio");
            return;
        }

        escribir(response, HttpServletResponse.SC_UNAUTHORIZED,
                "Debes iniciar sesión para continuar", "NO_AUTENTICADO");
    }

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException ex) throws IOException {

        if (!esPeticionDeApi(request)) {
            redirigir(request, response, panelDeLaSesion());
            return;
        }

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

    private boolean esPeticionDeApi(HttpServletRequest request) {
        String ruta = rutaRelativa(request);
        return ruta.startsWith("/api/");
    }

    /** Panel al que corresponde la cuenta autenticada. */
    private String panelDeLaSesion() {
        Authentication autenticacion =
                SecurityContextHolder.getContext().getAuthentication();

        if (autenticacion != null
                && autenticacion.getPrincipal() instanceof UsuarioSesion usuario) {

            if (UsuarioSesion.ROL_EMPRESA.equalsIgnoreCase(usuario.rol())) {
                return "/empresa";
            }

            if (UsuarioSesion.ROL_ADMINISTRADOR.equalsIgnoreCase(usuario.rol())) {
                return "/administracion";
            }

            return "/dashboard";
        }

        return "/inicio";
    }

    private void redirigir(HttpServletRequest request,
                           HttpServletResponse response,
                           String destino) throws IOException {

        if (response.isCommitted()) {
            return;
        }

        String contexto = request.getContextPath();
        String ruta = contexto.isEmpty() ? destino : contexto + destino;

        // Evita un bucle si el usuario ya está en la página de destino.
        if (ruta.equals(request.getRequestURI())) {
            ruta = contexto.isEmpty() ? "/" : contexto + "/";
        }

        response.setHeader("Cache-Control", "no-store");
        response.sendRedirect(ruta);
    }

    private String rutaRelativa(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contexto = request.getContextPath();

        if (uri == null) {
            return "";
        }

        if (!contexto.isEmpty() && uri.startsWith(contexto)) {
            return uri.substring(contexto.length());
        }

        return uri;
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
