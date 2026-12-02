package com.invenplay.demo.BD;

import java.math.BigDecimal;

/** Pago que se lista en el panel de la empresa o del administrador. */
public record PagoDto(
        Integer idPago,
        String referencia,
        String estado,
        BigDecimal valor,
        String moneda,
        int dias,
        int locales,
        String tipo,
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
                pago.getLocales(),
                pago.getTipo(),
                pago.getMetodoPago(),
                pago.getIdTransaccion(),
                pago.getFechaCreacion() != null ? pago.getFechaCreacion().toString() : null,
                pago.getFechaPago() != null ? pago.getFechaPago().toString() : null,
                pago.getFechaFinNueva() != null ? pago.getFechaFinNueva().toString() : null,
                nombreEmpresa
        );
    }
}
