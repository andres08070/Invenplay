package com.invenplay.demo.BD;

/**
 * Estado de una orden de pago. El frontend lo consulta después de volver de
 * Wompi para confirmar que los días quedaron aplicados.
 */
public record EstadoPagoDto(
        String referencia,
        String estado,
        int dias,
        boolean aprobado,
        String fechaFinSuscripcion,
        String mensaje
) {
}
