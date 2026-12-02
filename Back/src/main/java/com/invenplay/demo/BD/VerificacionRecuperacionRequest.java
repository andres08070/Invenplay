package com.invenplay.demo.BD;

/** Cuerpo para canjear el código por una contraseña nueva. */
public record VerificacionRecuperacionRequest(
        String correo,
        String codigo,
        String contrasena
) {
}
