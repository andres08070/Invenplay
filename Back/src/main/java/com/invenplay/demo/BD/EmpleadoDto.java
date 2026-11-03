package com.invenplay.demo.BD;

/**
 * Empleado de la empresa tal como se muestra en su panel. No incluye
 * contraseña ni datos internos.
 */
public record EmpleadoDto(
        Integer idUsuario,
        String nombre,
        String correo,
        String rol,
        String estado,
        String fechaRegistro
) {
}
