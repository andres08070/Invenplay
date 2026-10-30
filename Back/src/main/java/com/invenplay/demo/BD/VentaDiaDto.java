package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Ingresos y número de ventas de un día dentro del periodo del reporte.
 */
public class VentaDiaDto {

    private LocalDate fecha;
    private long ventas;
    private BigDecimal ingresos;

    public VentaDiaDto() {
    }

    public VentaDiaDto(LocalDate fecha, long ventas, BigDecimal ingresos) {
        this.fecha = fecha;
        this.ventas = ventas;
        this.ingresos = ingresos;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public long getVentas() {
        return ventas;
    }

    public void setVentas(long ventas) {
        this.ventas = ventas;
    }

    public BigDecimal getIngresos() {
        return ingresos;
    }

    public void setIngresos(BigDecimal ingresos) {
        this.ingresos = ingresos;
    }
}
