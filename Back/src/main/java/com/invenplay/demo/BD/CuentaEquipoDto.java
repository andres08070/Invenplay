package com.invenplay.demo.BD;

/** Cuenta de local o vendedor recién creada. */
public record CuentaEquipoDto(
        Integer idUsuario,
        String nombre,
        String correo,
        String rol
) {

    public static CuentaEquipoDto de(Usuario usuario) {
        return new CuentaEquipoDto(
                usuario.getIdUsuario(),
                usuario.getNombreEmpresa(),
                usuario.getCorreo(),
                usuario.getRol() != null ? usuario.getRol().getNombre() : null);
    }
}
