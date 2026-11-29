package com.invenplay.demo.BD;

import java.util.List;

/**
 * Listado de fiados con sus totales.
 */
public record FiadosDto(
        FiadoResumenDto resumen,
        List<FiadoDto> fiados
) {
}
