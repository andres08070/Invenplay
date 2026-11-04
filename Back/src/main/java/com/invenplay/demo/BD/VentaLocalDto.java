package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Total vendido y ganancia de un local en un periodo.
 */
public record VentaLocalDto(
        Integer idEmpleado,
        String nombre,
        BigDecimal total,
        long cantidad,
        BigDecimal ganancia
) {
}
