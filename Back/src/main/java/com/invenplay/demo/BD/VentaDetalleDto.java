package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Línea de venta tal como se muestra en el historial.
 */
public class VentaDetalleDto {

    private Integer idProducto;
    private String codigo;
    private String nombre;
    private String unidadMedida;
    private String categoria;
    private BigDecimal cantidad;
    private BigDecimal precioUnitario;
    private BigDecimal subtotal;

    public VentaDetalleDto() {
    }

    public VentaDetalleDto(VentaDetalle detalle) {
        this.idProducto = detalle.getProducto() != null
                ? detalle.getProducto().getIdProducto()
                : null;
        this.codigo = detalle.getCodigo();
        this.nombre = detalle.getNombre();
        this.unidadMedida = detalle.getUnidadMedida();
        this.categoria = detalle.getCategoria();
        this.cantidad = detalle.getCantidad();
        this.precioUnitario = detalle.getPrecioUnitario();
        this.subtotal = detalle.getSubtotal();
    }

    public Integer getIdProducto() {
        return idProducto;
    }

    public void setIdProducto(Integer idProducto) {
        this.idProducto = idProducto;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getUnidadMedida() {
        return unidadMedida;
    }

    public void setUnidadMedida(String unidadMedida) {
        this.unidadMedida = unidadMedida;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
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

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
    }
}
