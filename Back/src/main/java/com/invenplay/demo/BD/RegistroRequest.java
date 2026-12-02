package com.invenplay.demo.BD;

/**
 * Datos del registro público de una empresa.
 *
 * <p>Solo se piden los datos mínimos para operar: nombre, correo, contraseña
 * y la aceptación de los documentos legales. Teléfono y NIT son opcionales
 * (el NIT se puede completar después desde el panel).</p>
 */
public record RegistroRequest(
        String nombreEmpresa,
        String correo,
        String telefono,
        String nit,
        String contrasena,
        boolean aceptaTerminos,
        boolean aceptaDatos
) {
}
