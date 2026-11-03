package com.invenplay.demo.BD;

/**
 * Empresa disponible para asociar empleados desde el panel de
 * administración. Cada empleado se relaciona con una sola empresa.
 */
public record EmpresaAdminDto(
        Integer idUsuario,
        String nombre,
        String nit,
        String estado,
        long empleados
) {
}
