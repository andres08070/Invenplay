package com.invenplay.demo.BD;

import java.util.List;

/**
 * Caja de un local con su saldo y sus movimientos.
 */
public record CajaDetalleDto(
        Integer idEmpleado,
        String local,
        CajaResumenDto resumen,
        List<CajaMovimientoDto> movimientos,
        CajaSesionDto sesion,
        List<CajaSesionDto> ultimosCierres
) {
}
