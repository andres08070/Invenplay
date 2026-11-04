package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Venta de un local vista desde el panel de empresa.
 */
public record VentaEmpresaDto(
        Integer idVenta,
        OffsetDateTime fecha,
        Integer idEmpleado,
        String local,
        BigDecimal total,
        BigDecimal ganancia,
        List<VentaDetalleDto> detalles
) {
}
