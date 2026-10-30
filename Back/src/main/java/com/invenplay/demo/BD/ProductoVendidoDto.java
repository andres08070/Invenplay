package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Producto agregado dentro del periodo: unidades vendidas e ingresos.
 */
public class ProductoVendidoDto {

    private String nombre;
    private String categoria;
    private BigDecimal cantidad;
    private BigDecimal ingresos;

    public ProductoVendidoDto() {
    }

    public ProductoVendidoDto(String nombre, String categoria,
                              BigDecimal cantidad, BigDecimal ingresos) {
        this.nombre = nombre;
        this.categoria = categoria;
        this.cantidad = cantidad;
        this.ingresos = ingresos;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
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

    public BigDecimal getIngresos() {
        return ingresos;
    }

    public void setIngresos(BigDecimal ingresos) {
        this.ingresos = ingresos;
    }
}
