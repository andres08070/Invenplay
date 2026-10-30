package com.invenplay.demo.BD;

import java.math.BigDecimal;

/**
 * Totales de ventas que se muestran en la sección de ventas.
 */
public class ResumenVentasDto {

    private long ventasHoy;
    private BigDecimal ingresosHoy;
    private BigDecimal ingresosTotales;

    public ResumenVentasDto() {
    }

    public ResumenVentasDto(long ventasHoy, BigDecimal ingresosHoy,
                            BigDecimal ingresosTotales) {
        this.ventasHoy = ventasHoy;
        this.ingresosHoy = ingresosHoy;
        this.ingresosTotales = ingresosTotales;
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

    public BigDecimal getIngresosTotales() {
        return ingresosTotales;
    }

    public void setIngresosTotales(BigDecimal ingresosTotales) {
        this.ingresosTotales = ingresosTotales;
    }
}
