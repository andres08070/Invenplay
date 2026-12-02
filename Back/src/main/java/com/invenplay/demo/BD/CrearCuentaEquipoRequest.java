package com.invenplay.demo.BD;

/**
 * Datos para que una empresa cree su primer local o su primer vendedor.
 */
public record CrearCuentaEquipoRequest(
        String nombre,
        String correo,
        String telefono,
        String contrasena
) {
}
