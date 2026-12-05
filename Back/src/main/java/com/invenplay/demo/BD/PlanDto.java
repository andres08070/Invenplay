package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Plan de suscripción tal como se muestra en la página de inicio y en el
 * panel de la empresa. {@code promocion} es el indicador que resalta la
 * tarjeta con el distintivo "En promoción".
 */
public record PlanDto(
        Integer idPlan,
        int dias,
        BigDecimal precio,
        BigDecimal precioDia,
        BigDecimal ivaPorcentaje,
        String descripcion,
        String etiqueta,
        boolean promocion,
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
                plan.isPromocion(),
                plan.isActivo(),
                plan.getOrden()
        );
    }
}
