package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Cuerpo para registrar un ingreso o retiro manual de caja.
 */
public class CajaMovimientoRequest {

    /** INGRESO o RETIRO. */
    private String tipo;

    /** FISICO o DIGITAL. */
    private String medio;

    private BigDecimal monto;
    private String descripcion;

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getMedio() {
        return medio;
    }

    public void setMedio(String medio) {
        this.medio = medio;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public void setMonto(BigDecimal monto) {
        this.monto = monto;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }
}
