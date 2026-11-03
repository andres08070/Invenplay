package com.invenplay.demo.config;

import tools.jackson.databind.json.JsonMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Bloquea las operaciones de inventario, ventas, reportes y búsqueda de
 * productos cuando la suscripción efectiva de la empresa venció.
 *
 * <p>El administrador queda excluido. Los endpoints de sesión, perfil,
 * contraseña y consulta de suscripción siguen disponibles para que el
 * usuario pueda ver su estado y renovar.</p>
 */
@Component
public class SuscripcionInterceptor implements HandlerInterceptor {

    private final JsonMapper objectMapper;

    public SuscripcionInterceptor(JsonMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws IOException {

        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        Authentication autenticacion =
                SecurityContextHolder.getContext().getAuthentication();

        if (autenticacion == null
                || !(autenticacion.getPrincipal() instanceof UsuarioSesion usuario)
                || usuario.esAdministrador()
                || usuario.tieneSuscripcionVigente()) {
            return true;
        }

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("success", false);
        cuerpo.put("codigo", "SUSCRIPCION_VENCIDA");
        cuerpo.put("message",
                "La suscripción de la empresa venció. Contacta al administrador para renovarla");

        objectMapper.writeValue(response.getWriter(), cuerpo);
        return false;
    }
}
