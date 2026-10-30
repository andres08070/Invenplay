package com.invenplay.demo.BD;

/**
 * Datos del inventario que se envían al dashboard al iniciar sesión.
 */
public class ResumenInventarioDto {

    private long totalProductos;
    private long stockBajo;
    private long movimientosHoy;

    public ResumenInventarioDto() {
    }

    public ResumenInventarioDto(long totalProductos, long stockBajo, long movimientosHoy) {
        this.totalProductos = totalProductos;
        this.stockBajo = stockBajo;
        this.movimientosHoy = movimientosHoy;
    }

    public long getTotalProductos() {
        return totalProductos;
    }

    public void setTotalProductos(long totalProductos) {
        this.totalProductos = totalProductos;
    }

    public long getStockBajo() {
        return stockBajo;
    }

    public void setStockBajo(long stockBajo) {
        this.stockBajo = stockBajo;
    }

    public long getMovimientosHoy() {
        return movimientosHoy;
    }

    public void setMovimientosHoy(long movimientosHoy) {
        this.movimientosHoy = movimientosHoy;
    }
}
