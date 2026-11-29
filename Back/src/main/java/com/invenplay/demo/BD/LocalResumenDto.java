package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Resumen de un local (empleado) para el panel de empresa: cuántos
 * productos tiene, cuánto stock, cómo van sus ventas y su ganancia.
 */
public record LocalResumenDto(
        Integer idEmpleado,
        String nombre,
        String correo,
        String estado,
        long productos,
        BigDecimal stock,
        long stockBajo,
        BigDecimal cajaFisica,
        BigDecimal cajaDigital,
        BigDecimal ventasPeriodo,
        long ventasCantidad,
        BigDecimal ventasHoy,
        BigDecimal gananciaPeriodo
) {
}
