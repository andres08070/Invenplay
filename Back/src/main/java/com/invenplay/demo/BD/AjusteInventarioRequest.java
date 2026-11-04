package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Petición para restar unidades o eliminar un producto del inventario.
 */
public class AjusteInventarioRequest {

    private String tipo;
    private BigDecimal cantidad;
    private String motivo;

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public void setCantidad(BigDecimal cantidad) {
        this.cantidad = cantidad;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }
}
