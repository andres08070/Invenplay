package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Saldos de la caja de un local por medio de pago.
 */
public record CajaResumenDto(
        BigDecimal fisico,
        BigDecimal digital,
        BigDecimal total
) {
}
