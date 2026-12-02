package com.invenplay.demo.BD;

/** Respuesta del registro: lo justo para que el frontend confirme la cuenta. */
public record RegistroDto(
        Integer idUsuario,
        String nombreEmpresa,
        String correo,
        String nit,
        String fechaFinSuscripcion,
        int diasPrueba
) {

    public static RegistroDto de(Usuario usuario, int diasPrueba) {
        return new RegistroDto(
                usuario.getIdUsuario(),
                usuario.getNombreEmpresa(),
                usuario.getCorreo(),
                usuario.getNit(),
                usuario.getFechaFinSuscripcion() != null
                        ? usuario.getFechaFinSuscripcion().toString()
                        : null,
                diasPrueba);
    }
}
