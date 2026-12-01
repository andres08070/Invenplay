package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Datos que el backend entrega al frontend para iniciar el pago en Wompi.
 * La URL ya viene firmada con el secreto de integridad, así que el navegador
 * no puede alterar ni el monto ni la referencia.
 */
public record OrdenPagoDto(
        String referencia,
        BigDecimal valor,
        long montoCentavos,
        String moneda,
        String urlCheckout,
        String fechaExpiracion,
        String llavePublica
) {
}
