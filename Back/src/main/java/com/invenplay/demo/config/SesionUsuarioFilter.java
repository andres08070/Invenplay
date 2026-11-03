package com.invenplay.demo.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refresca en cada petición los datos de la cuenta autenticada.
 *
 * <p>Así un cambio de rol, de empresa, de estado o una baja hecha desde el
 * panel de administración surte efecto sin esperar a que caduque la sesión.
 * Si la cuenta ya no es válida, la sesión se invalida.</p>
 */
public class SesionUsuarioFilter extends OncePerRequestFilter {

    private final SesionServicio sesionServicio;

    public SesionUsuarioFilter(SesionServicio sesionServicio) {
        this.sesionServicio = sesionServicio;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        // El backend solo atiende /api/**; no se consulta la base de datos
        // para recursos estáticos ni para el despachador de errores.
        if (!request.getRequestURI().startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        Authentication autenticacion =
                SecurityContextHolder.getContext().getAuthentication();

        if (autenticacion != null
                && autenticacion.getPrincipal() instanceof UsuarioSesion actual) {

            Optional<UsuarioSesion> recargado =
                    sesionServicio.cargar(actual.idUsuario());

            if (recargado.isEmpty()) {
                SecurityContextHolder.clearContext();
                HttpSession sesion = request.getSession(false);
                if (sesion != null) {
                    sesion.invalidate();
                }
            } else if (!recargado.get().equals(actual)) {
                sesionServicio.publicar(request, response, recargado.get());
            }
        }

        filterChain.doFilter(request, response);
    }
}
