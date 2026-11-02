package com.invenplay.demo.Servicio;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Centraliza el manejo de contraseñas.
 *
 * <p>Las contraseñas nuevas se almacenan con BCrypt. Los registros creados
 * antes de esta implementación (texto plano) siguen siendo válidos para no
 * romper el inicio de sesión, pero se actualizan a BCrypt en el primer acceso
 * correcto.</p>
 */
@Service
public class ContrasenaServicio {

    private static final String[] PREFIJOS_BCRYPT = {"$2a$", "$2b$", "$2y$"};

    private final BCryptPasswordEncoder codificador = new BCryptPasswordEncoder();

    /** Genera el hash que debe guardarse en la base de datos. */
    public String hashear(String contrasena) {
        return codificador.encode(contrasena);
    }

    /** Indica si el valor almacenado ya está protegido con BCrypt. */
    public boolean esHash(String valor) {
        if (valor == null) {
            return false;
        }
        for (String prefijo : PREFIJOS_BCRYPT) {
            if (valor.startsWith(prefijo)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Compara una contraseña en texto plano con el valor almacenado.
     * Soporta los registros antiguos en texto plano para migrarlos.
     */
    public boolean coincide(String contrasena, String almacenada) {
        if (contrasena == null || almacenada == null) {
            return false;
        }
        if (esHash(almacenada)) {
            return codificador.matches(contrasena, almacenada);
        }
        return MessageDigest.isEqual(
                contrasena.getBytes(StandardCharsets.UTF_8),
                almacenada.getBytes(StandardCharsets.UTF_8));
    }
}
