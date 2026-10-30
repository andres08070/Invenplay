package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Un producto dentro de la venta que envía el dashboard.
 */
public class VentaItemRequest {

    private Integer idProducto;
    private BigDecimal cantidad;
    private BigDecimal precioUnitario;

    public VentaItemRequest() {
    }

    public Integer getIdProducto() {
        return idProducto;
    }

    public void setIdProducto(Integer idProducto) {
        this.idProducto = idProducto;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public void setCantidad(BigDecimal cantidad) {
        this.cantidad = cantidad;
    }

    public BigDecimal getPrecioUnitario() {
        return precioUnitario;
    }

    public void setPrecioUnitario(BigDecimal precioUnitario) {
        this.precioUnitario = precioUnitario;
    }
}
