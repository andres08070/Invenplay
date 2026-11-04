package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.util.List;

/**
 * Ventas de todos los locales de una empresa en un periodo, con la
 * ganancia neta.
 */
public record VentasEmpresaDto(
        int dias,
        BigDecimal total,
        BigDecimal ganancia,
        long cantidad,
        BigDecimal ticketPromedio,
        List<VentaEmpresaDto> ventas
) {
}
