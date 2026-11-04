package com.invenplay.demo.config;

import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Latido del dashboard. Mientras el dashboard está abierto y visible envía
 * un latido cada pocos segundos; si deja de llegar durante 30 segundos, la
 * sesión se considera abandonada y se cierra.
 */
@Service
public class SesionActividadServicio {

    private static final Duration LIMITE = Duration.ofSeconds(30);

    private final Map<String, Instant> latidos = new ConcurrentHashMap<>();

    public void latir(HttpSession sesion) {
        if (sesion != null) {
            latir(sesion.getId());
        }
    }

    public void latir(String idSesion) {
        if (idSesion != null) {
            latidos.put(idSesion, Instant.now());
        }
    }

    /** Indica si la sesión dejó de latir por más de 30 segundos. */
    public boolean vencida(String idSesion) {
        if (idSesion == null) {
            return false;
        }

        Instant ultimo = latidos.get(idSesion);

        if (ultimo == null) {
            return false;
        }

        if (Instant.now().isAfter(ultimo.plus(LIMITE))) {
            latidos.remove(idSesion, ultimo);
            return true;
        }

        return false;
    }

    public void olvidar(String idSesion) {
        if (idSesion != null) {
            latidos.remove(idSesion);
        }
    }
}
