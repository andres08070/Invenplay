package com.invenplay.demo.BD;

import java.math.BigDecimal;

/** Pago de suscripción que se lista en el panel de la empresa o del admin. */
public record PagoDto(
        Integer idPago,
        String referencia,
        String estado,
        BigDecimal valor,
        String moneda,
        int dias,
        String metodoPago,
        String idTransaccion,
        String fechaCreacion,
        String fechaPago,
        String fechaFinNueva,
        String empresa
) {

    public static PagoDto de(PagoSuscripcion pago, String nombreEmpresa) {
        return new PagoDto(
                pago.getIdPago(),
                pago.getReferencia(),
                pago.getEstado(),
                pago.getValor(),
                pago.getMoneda(),
                pago.getDias() != null ? pago.getDias() : 0,
                pago.getMetodoPago(),
                pago.getIdTransaccion(),
                pago.getFechaCreacion() != null ? pago.getFechaCreacion().toString() : null,
                pago.getFechaPago() != null ? pago.getFechaPago().toString() : null,
                pago.getFechaFinNueva() != null ? pago.getFechaFinNueva().toString() : null,
                nombreEmpresa
        );
    }
}
