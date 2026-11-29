package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Deuda (venta fiada) tal como se muestra en el panel.
 */
public record FiadoDto(
        Integer idFiado,
        Integer idVenta,
        String deudorNombre,
        String deudorDocumento,
        String deudorTelefono,
        String nota,
        BigDecimal monto,
        BigDecimal montoPagado,
        BigDecimal saldo,
        OffsetDateTime fecha,
        OffsetDateTime fechaVencimiento,
        String estado,
        OffsetDateTime fechaPago,
        String medioPago,
        Integer idEmpleado,
        String local,
        Integer idVendedor,
        String vendedor
) {
}
