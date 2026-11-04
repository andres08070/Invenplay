package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.util.List;

/**
 * Ventas de un periodo agrupadas por local, con la ganancia neta.
 */
public record VentasPorLocalDto(
        int dias,
        BigDecimal total,
        BigDecimal ganancia,
        List<VentaLocalDto> locales
) {
}
