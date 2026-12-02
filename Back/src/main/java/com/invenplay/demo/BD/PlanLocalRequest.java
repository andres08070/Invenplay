package com.invenplay.demo.BD;

import java.math.BigDecimal;

/** Cuerpo para crear o editar un paquete de locales desde el panel admin. */
public record PlanLocalRequest(
        Integer locales,
        Integer dias,
        BigDecimal precio,
        String descripcion,
        String etiqueta,
        Boolean activo,
        Integer orden
) {
}
