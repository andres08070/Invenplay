package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Producto del inventario tal como se muestra en el dashboard.
 */
public class ProductoInventarioDto {

    private Integer idProducto;
    private String codigo;
    private String codigoBarras;
    private String nombre;
    private String descripcion;
    private String categoria;
    private BigDecimal cantidad;
    private String unidadMedida;
    private BigDecimal precioCompra;
    private BigDecimal precioVenta;
    private String estado;

    public ProductoInventarioDto(Inventario producto) {
        this.idProducto = producto.getIdProducto();
        this.codigo = producto.getCodigo();
        this.codigoBarras = producto.getCodigoBarras();
        this.nombre = producto.getNombre();
        this.descripcion = producto.getDescripcion();
        this.categoria = producto.getCategoria();
        this.cantidad = producto.getCantidad();
        this.unidadMedida = producto.getUnidadMedida();
        this.precioCompra = producto.getPrecioCompra();
        this.precioVenta = producto.getPrecioVenta();
        this.estado = producto.getEstado() != null ? producto.getEstado().getNombre() : "";
    }

    public Integer getIdProducto() {
        return idProducto;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getCodigoBarras() {
        return codigoBarras;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getCategoria() {
        return categoria;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public String getUnidadMedida() {
        return unidadMedida;
    }

    public BigDecimal getPrecioCompra() {
        return precioCompra;
    }

    public BigDecimal getPrecioVenta() {
        return precioVenta;
    }

    public String getEstado() {
        return estado;
    }
}
