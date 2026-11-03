package com.invenplay.demo.Servicio;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Límite simple de intentos de inicio de sesión por IP y correo, en memoria.
 *
 * <p>Frena la fuerza bruta sin base de datos. Al reiniciar el servidor se
 * reinician los contadores, lo cual es aceptable para una sola instancia.
 * Con varias instancias habría que moverlo a un almacén compartido.</p>
 */
@Service
public class IntentosLoginServicio {

    private static final int MAX_INTENTOS = 5;
    private static final Duration VENTANA = Duration.ofMinutes(10);

    private final Map<String, Deque<Instant>> fallos = new ConcurrentHashMap<>();

    /** Indica si la clave (IP + correo) superó los intentos permitidos. */
    public boolean estaBloqueado(String clave) {
        Deque<Instant> intentos = fallos.get(clave);
        if (intentos == null) {
            return false;
        }

        synchronized (intentos) {
            limpiar(intentos);
            if (intentos.isEmpty()) {
                fallos.remove(clave);
                return false;
            }
            return intentos.size() >= MAX_INTENTOS;
        }
    }

    /** Registra un intento fallido. */
    public void registrarFallo(String clave) {
        Deque<Instant> intentos =
                fallos.computeIfAbsent(clave, k -> new ArrayDeque<>());

        synchronized (intentos) {
            limpiar(intentos);
            intentos.addLast(Instant.now());
        }
    }

    /** Borra los fallos tras un inicio de sesión correcto. */
    public void limpiar(String clave) {
        fallos.remove(clave);
    }

    private void limpiar(Deque<Instant> intentos) {
        Instant limite = Instant.now().minus(VENTANA);
        while (!intentos.isEmpty() && intentos.peekFirst().isBefore(limite)) {
            intentos.removeFirst();
        }
    }
}
