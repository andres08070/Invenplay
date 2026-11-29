package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Totales de fiados pendientes y pagados.
 */
public record FiadoResumenDto(
        long pendientes,
        BigDecimal montoPendiente,
        long pagados,
        BigDecimal montoPagado
) {
}
