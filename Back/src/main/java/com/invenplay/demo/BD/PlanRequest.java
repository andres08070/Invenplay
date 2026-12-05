package com.invenplay.demo.BD;

import java.math.BigDecimal;

/** Cuerpo para crear o editar un plan de suscripción desde el panel admin. */
public record PlanRequest(
        Integer dias,
        BigDecimal precio,
        BigDecimal ivaPorcentaje,
        String descripcion,
        String etiqueta,
        Boolean promocion,
        Boolean activo,
        Integer orden
) {
}
