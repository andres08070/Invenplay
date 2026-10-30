package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Ingresos agrupados por categoría de producto dentro del periodo.
 */
public class CategoriaVentaDto {

    private String categoria;
    private BigDecimal ingresos;
    private BigDecimal cantidad;

    public CategoriaVentaDto() {
    }

    public CategoriaVentaDto(String categoria, BigDecimal ingresos, BigDecimal cantidad) {
        this.categoria = categoria;
        this.ingresos = ingresos;
        this.cantidad = cantidad;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public BigDecimal getIngresos() {
        return ingresos;
    }

    public void setIngresos(BigDecimal ingresos) {
        this.ingresos = ingresos;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public void setCantidad(BigDecimal cantidad) {
        this.cantidad = cantidad;
    }
}
