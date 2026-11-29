package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Movimiento de caja listo para el panel.
 */
public record CajaMovimientoDto(
        Integer idMovimiento,
        String tipo,
        String medio,
        BigDecimal monto,
        String descripcion,
        OffsetDateTime fecha,
        Integer idVenta
) {
}
