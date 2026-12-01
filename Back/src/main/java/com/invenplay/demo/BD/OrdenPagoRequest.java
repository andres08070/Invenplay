package com.invenplay.demo.BD;

/**
 * Cuerpo para crear una orden de pago. Solo se acepta el plan: el valor y los
 * días los resuelve el servidor.
 */
public record OrdenPagoRequest(Integer idPlan) {
}
