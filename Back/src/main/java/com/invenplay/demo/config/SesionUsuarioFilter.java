package com.invenplay.demo.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refresca en cada petición los datos de la cuenta autenticada y aplica el
 * cierre de sesión forzado desde el panel de administración.
 *
 * <p>Así un cambio de rol, de empresa, de estado o una baja hecha desde el
 * panel de administración surte efecto sin esperar a que caduque la sesión.
 * Si la cuenta ya no es válida o el administrador cerró su sesión, la sesión
 * se invalida.</p>
 */
public class SesionUsuarioFilter extends OncePerRequestFilter {

    /** Páginas que requieren una sesión válida. */
    private static final Set<String> PAGINAS_PRIVADAS = Set.of(
            "/dashboard",
            "/empresa",
            "/administracion");

    private final SesionServicio sesionServicio;
    private final SessionRegistry registroSesiones;
    private final SesionActividadServicio actividad;

    public SesionUsuarioFilter(SesionServicio sesionServicio,
                               SessionRegistry registroSesiones,
                               SesionActividadServicio actividad) {
        this.sesionServicio = sesionServicio;
        this.registroSesiones = registroSesiones;
        this.actividad = actividad;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        // La base de datos solo se consulta para la API y para las páginas
        // privadas. Los recursos estáticos, el login y las páginas legales
        // no necesitan cargar la sesión.
        if (!requiereValidacion(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        // Cierre de sesión forzado o por falta de latido del dashboard: se
        // invalida en la siguiente petición del usuario.
        HttpSession sesionActual = request.getSession(false);

        if (sesionActual != null) {
            String idSesion = sesionActual.getId();
            SessionInformation informacion =
                    registroSesiones.getSessionInformation(idSesion);

            if (informacion != null) {
                boolean cerrada = informacion.isExpired()
                        || actividad.vencida(idSesion);

                if (cerrada) {
                    informacion.expireNow();
                    registroSesiones.removeSessionInformation(idSesion);
                    actividad.olvidar(idSesion);
                    SecurityContextHolder.clearContext();

                    try {
                        sesionActual.invalidate();
                    } catch (IllegalStateException ignored) {
                        // La sesión ya estaba invalidada.
                    }

                    filterChain.doFilter(request, response);
                    return;
                }

                // Hay actividad: se refresca el latido.
                actividad.latir(idSesion);
            }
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

    private boolean requiereValidacion(HttpServletRequest request) {
        String ruta = rutaRelativa(request);
        return ruta.startsWith("/api/") || PAGINAS_PRIVADAS.contains(ruta);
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
}
