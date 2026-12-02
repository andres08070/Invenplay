package com.invenplay.demo.BD;

/**
 * Estado del equipo de una empresa: membresía, locales usados y licencias
 * vigentes, y si el primer local ya tiene vendedor.
 */
public record EstadoEquipoDto(
        boolean suscripcionVigente,
        int diasRestantes,
        boolean tieneLocal,
        Integer idLocal,
        String nombreLocal,
        boolean tieneVendedor,
        boolean esPrimerLocal,
        int localesUsados,
        int localesPermitidos,
        boolean puedeCrearLocal,
        int localesLicenciados
) {
}
