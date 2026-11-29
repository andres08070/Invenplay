package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Resumen de una sesión de caja para la pantalla y el reporte de cierres.
 */
public record CajaSesionDto(
        Integer idSesion,
        Integer idEmpleado,
        String local,
        String estado,
        OffsetDateTime fechaApertura,
        OffsetDateTime fechaCierre,
        BigDecimal saldoInicialFisico,
        BigDecimal saldoInicialDigital,
        BigDecimal esperadoFisico,
        BigDecimal esperadoDigital,
        BigDecimal contadoFisico,
        BigDecimal contadoDigital,
        BigDecimal diferenciaFisico,
        BigDecimal diferenciaDigital,
        String notas
) {
}
