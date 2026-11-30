package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Devolución tal como se muestra en el recibo y en el historial. */
public record DevolucionDto(
        Integer idDevolucion,
        String devueltoPor,
        String documento,
        String motivo,
        String metodoReembolso,
        BigDecimal monto,
        OffsetDateTime fecha
) {

    public DevolucionDto(DevolucionVenta devolucion) {
        this(
                devolucion.getIdDevolucion(),
                devolucion.getDevueltoPor(),
                devolucion.getDocumento(),
                devolucion.getMotivo(),
                devolucion.getMetodoReembolso(),
                devolucion.getMonto(),
                devolucion.getFecha());
    }
}
