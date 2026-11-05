package com.invenplay.demo.config;

import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Service;

/**
 * Registro de las sesiones activas de cada cuenta.
 *
 * <p>Se apoya en el {@link SessionRegistry} de Spring Security: el registro
 * guarda el id de sesión por usuario y se limpia cuando la sesión se
 * destruye (cierre de sesión o caducidad), gracias a
 * {@code HttpSessionEventPublisher}. Una sesión sin latido del dashboard
 * durante 30 segundos se considera abandonada.</p>
 *
 * <p>Una cuenta puede tener varias sesiones abiertas a la vez (varios
 * dispositivos o pestañas). El registro sirve para mostrar quién está en
 * línea y para que el administrador cierre esas sesiones cuando haga
 * falta.</p>
 */
@Service
public class SesionUnicaServicio {

    private final SessionRegistry registro;
    private final SesionActividadServicio actividad;

    public SesionUnicaServicio(SessionRegistry registro,
                               SesionActividadServicio actividad) {
        this.registro = registro;
        this.actividad = actividad;
    }

    /**
     * Indica si la cuenta ya tiene una sesión válida abierta. Las sesiones
     * sin latido reciente no cuentan.
     */
    public boolean tieneSesionActiva(Integer idUsuario) {
        if (idUsuario == null) {
            return false;
        }

        boolean activa = false;

        for (SessionInformation sesion : registro.getAllSessions(idUsuario, false)) {
            if (sesion.isExpired()) {
                continue;
            }

            if (actividad.vencida(sesion.getSessionId())) {
                sesion.expireNow();
                continue;
            }

            activa = true;
        }

        return activa;
    }

    /** Registra la sesión HTTP recién creada para la cuenta. */
    public void registrar(Integer idUsuario, HttpSession sesion) {
        if (idUsuario == null || sesion == null) {
            return;
        }

        registro.registerNewSession(sesion.getId(), idUsuario);
        actividad.latir(sesion);
    }

    /** Libera la sesión al cerrar sesión. */
    public void liberar(HttpSession sesion) {
        if (sesion == null) {
            return;
        }

        try {
            String id = sesion.getId();
            actividad.olvidar(id);
            registro.removeSessionInformation(id);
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
