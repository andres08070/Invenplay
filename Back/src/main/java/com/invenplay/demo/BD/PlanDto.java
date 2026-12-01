package com.invenplay.demo.BD;

import java.math.BigDecimal;

/** Plan de suscripción tal como se muestra en el panel de la empresa. */
public record PlanDto(
        Integer idPlan,
        int dias,
        BigDecimal precio,
        BigDecimal precioDia,
        BigDecimal ivaPorcentaje,
        String descripcion,
        String etiqueta,
        boolean activo,
        int orden
) {

    public static PlanDto de(PlanSuscripcion plan) {
        return new PlanDto(
                plan.getIdPlan(),
                plan.getDias(),
                plan.getPrecio(),
                plan.getPrecioDia(),
                plan.getIvaPorcentaje(),
                plan.getDescripcion(),
                plan.getEtiqueta(),
                plan.isActivo(),
                plan.getOrden()
        );
    }
}
