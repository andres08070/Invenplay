package com.invenplay.demo.BD;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Venta completa (cabecera + líneas) para el historial del dashboard.
 */
public class VentaDto {

    private Integer idVenta;
    private OffsetDateTime fecha;
    private BigDecimal total;
    private List<VentaDetalleDto> detalles;

    public VentaDto() {
    }

    public VentaDto(Venta venta) {
        this.idVenta = venta.getIdVenta();
        this.fecha = venta.getFecha();
        this.total = venta.getTotal();
        this.detalles = venta.getDetalles()
                .stream()
                .map(VentaDetalleDto::new)
                .toList();
    }

    public Integer getIdVenta() {
        return idVenta;
    }

    public void setIdVenta(Integer idVenta) {
        this.idVenta = idVenta;
    }

    public OffsetDateTime getFecha() {
        return fecha;
    }

    public void setFecha(OffsetDateTime fecha) {
        this.fecha = fecha;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }

    public List<VentaDetalleDto> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<VentaDetalleDto> detalles) {
        this.detalles = detalles;
    }
}
