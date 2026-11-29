package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Cuerpo para cobrar un fiado. Si no se indica monto se cobra el saldo
 * completo; si se indica, se registra un abono parcial.
 */
public class PagoFiadoRequest {

    /** FISICO o DIGITAL. */
    private String medioPago;

    private BigDecimal monto;

    public String getMedioPago() {
        return medioPago;
    }

    public void setMedioPago(String medioPago) {
        this.medioPago = medioPago;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public void setMonto(BigDecimal monto) {
        this.monto = monto;
    }
}
