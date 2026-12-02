package com.invenplay.demo.BD;

import java.math.BigDecimal;

/** Paquete de locales adicionales tal como se muestra en el panel. */
public record PlanLocalDto(
        Integer idPlanLocal,
        int locales,
        int dias,
        BigDecimal precio,
        BigDecimal precioLocal,
        String descripcion,
        String etiqueta,
        boolean activo,
        int orden
) {

    public static PlanLocalDto de(PlanLocal plan) {
        return new PlanLocalDto(
                plan.getIdPlanLocal(),
                plan.getLocales(),
                plan.getDias(),
                plan.getPrecio(),
                plan.getPrecioLocal(),
                plan.getDescripcion(),
                plan.getEtiqueta(),
                plan.isActivo(),
                plan.getOrden());
    }
}
