package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.util.List;

/**
 * Inventario de un local con su resumen, para el panel de empresa.
 */
public record LocalInventarioDto(
        LocalResumenDto local,
        List<ProductoInventarioDto> productos,
        ResumenInventarioDto resumen
) {
}
