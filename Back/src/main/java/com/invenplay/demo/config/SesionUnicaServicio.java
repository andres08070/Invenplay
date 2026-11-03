package com.invenplay.demo.config;

import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Service;

/**
 * Controla que una cuenta tenga una sola sesión activa a la vez.
 *
 * <p>Se apoya en el {@link SessionRegistry} de Spring Security: el registro
 * guarda el id de sesión por usuario y se limpia cuando la sesión se
 * destruye (cierre de sesión o caducidad), gracias a
 * {@code HttpSessionEventPublisher}.</p>
 */
@Service
public class SesionUnicaServicio {

    private final SessionRegistry registro;

    public SesionUnicaServicio(SessionRegistry registro) {
        this.registro = registro;
    }

    /** Indica si la cuenta ya tiene una sesión válida abierta. */
    public boolean tieneSesionActiva(Integer idUsuario) {
        if (idUsuario == null) {
            return false;
        }

        return registro.getAllSessions(idUsuario, false).stream()
                .anyMatch(sesion -> !sesion.isExpired());
    }

    /** Registra la sesión HTTP recién creada para la cuenta. */
    public void registrar(Integer idUsuario, HttpSession sesion) {
        if (idUsuario == null || sesion == null) {
            return;
        }
        registro.registerNewSession(sesion.getId(), idUsuario);
    }

    /** Libera la sesión al cerrar sesión. */
    public void liberar(HttpSession sesion) {
        if (sesion == null) {
            return;
        }

        try {
            registro.removeSessionInformation(sesion.getId());
        } catch (IllegalStateException ignored) {
            // La sesión ya estaba invalidada.
        }
    }

    /**
     * Marca como expiradas las sesiones activas de una cuenta para que el
     * administrador pueda cerrarlas. La sesión HTTP se invalida en la
     * siguiente petición del usuario (lo hace {@link SesionUsuarioFilter}).
     *
     * @return cuántas sesiones se marcaron.
     */
    public int cerrarSesionesDe(Integer idUsuario) {
        if (idUsuario == null) {
            return 0;
        }

        List<SessionInformation> sesiones =
                registro.getAllSessions(idUsuario, false);

        sesiones.forEach(SessionInformation::expireNow);
        return sesiones.size();
    }
}

