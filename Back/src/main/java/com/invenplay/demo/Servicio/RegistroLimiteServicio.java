package com.invenplay.demo.Servicio;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

/**
 * Límite de registros por IP, en memoria.
 *
 * <p>Evita que una misma IP cree decenas de cuentas de prueba en minutos.
 * Al reiniciar el servidor se reinicia el contador, lo cual es aceptable para
 * una sola instancia.</p>
 */
@Service
public class RegistroLimiteServicio {

    private static final int MAX_REGISTROS = 5;
    private static final Duration VENTANA = Duration.ofHours(1);

    private final Map<String, Deque<Instant>> registros = new ConcurrentHashMap<>();

    /** Indica si la IP todavía puede registrar una cuenta. */
    public boolean permitido(String ip) {

        if (ip == null || ip.isBlank()) {
            return true;
        }

        Deque<Instant> intentos = registros.get(ip);

        if (intentos == null) {
            return true;
        }

        synchronized (intentos) {
            limpiar(intentos);
            return intentos.size() < MAX_REGISTROS;
        }
    }

    /** Anota un registro hecho desde esa IP. */
    public void registrar(String ip) {

        if (ip == null || ip.isBlank()) {
            return;
        }

        Deque<Instant> intentos =
                registros.computeIfAbsent(ip, clave -> new ArrayDeque<>());

        synchronized (intentos) {
            limpiar(intentos);
            intentos.addLast(Instant.now());
        }
    }

    private void limpiar(Deque<Instant> intentos) {
        Instant limite = Instant.now().minus(VENTANA);
        while (!intentos.isEmpty() && intentos.peekFirst().isBefore(limite)) {
            intentos.removeFirst();
        }
    }
}
