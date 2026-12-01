package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Resumen de los pagos filtrados en el panel de administración.
 */
public record ResumenPagosDto(
        int cantidad,
        int pendientes,
        BigDecimal aprobado,
        BigDecimal pendiente,
        String desde
) {
}
