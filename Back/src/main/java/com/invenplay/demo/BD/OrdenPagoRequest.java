package com.invenplay.demo.BD;

/**
 * Cuerpo para crear una orden de pago. Solo se acepta el plan y el tipo
 * ({@code SUSCRIPCION} o {@code LOCALES}): el valor y las unidades los
 * resuelve el servidor.
 */
public record OrdenPagoRequest(Integer idPlan, String tipo) {
}
