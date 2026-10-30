package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Totales principales del reporte de ventas.
 */
public class ResumenReporteDto {

    private int dias;

    private long ventasPeriodo;
    private BigDecimal ingresosPeriodo;
    private BigDecimal costosPeriodo;
    private BigDecimal gananciaNeta;
    private BigDecimal margenGanancia;
    private BigDecimal unidadesPeriodo;

    private long ventasHoy;
    private BigDecimal ingresosHoy;

    private long ventasTotales;
    private BigDecimal ingresosTotales;

    public ResumenReporteDto() {
    }

    public int getDias() {
        return dias;
    }

    public void setDias(int dias) {
        this.dias = dias;
    }

    public long getVentasPeriodo() {
        return ventasPeriodo;
    }

    public void setVentasPeriodo(long ventasPeriodo) {
        this.ventasPeriodo = ventasPeriodo;
    }

    public BigDecimal getIngresosPeriodo() {
        return ingresosPeriodo;
    }

    public void setIngresosPeriodo(BigDecimal ingresosPeriodo) {
        this.ingresosPeriodo = ingresosPeriodo;
    }

    public BigDecimal getCostosPeriodo() {
        return costosPeriodo;
    }

    public void setCostosPeriodo(BigDecimal costosPeriodo) {
        this.costosPeriodo = costosPeriodo;
    }

    public BigDecimal getGananciaNeta() {
        return gananciaNeta;
    }

    public void setGananciaNeta(BigDecimal gananciaNeta) {
        this.gananciaNeta = gananciaNeta;
    }

    public BigDecimal getMargenGanancia() {
        return margenGanancia;
    }

    public void setMargenGanancia(BigDecimal margenGanancia) {
        this.margenGanancia = margenGanancia;
    }

    public BigDecimal getUnidadesPeriodo() {
        return unidadesPeriodo;
    }

    public void setUnidadesPeriodo(BigDecimal unidadesPeriodo) {
        this.unidadesPeriodo = unidadesPeriodo;
    }

    public long getVentasHoy() {
        return ventasHoy;
    }

    public void setVentasHoy(long ventasHoy) {
        this.ventasHoy = ventasHoy;
    }

    public BigDecimal getIngresosHoy() {
        return ingresosHoy;
    }

    public void setIngresosHoy(BigDecimal ingresosHoy) {
        this.ingresosHoy = ingresosHoy;
    }

    public long getVentasTotales() {
        return ventasTotales;
    }

    public void setVentasTotales(long ventasTotales) {
        this.ventasTotales = ventasTotales;
    }

    public BigDecimal getIngresosTotales() {
        return ingresosTotales;
    }

    public void setIngresosTotales(BigDecimal ingresosTotales) {
        this.ingresosTotales = ingresosTotales;
    }
}
