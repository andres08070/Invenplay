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
    private String metodoPago;
    private String estadoPago;
    private boolean devuelta;
    private DevolucionDto devolucion;
    private Integer idEmpleado;
    private Integer idVendedor;
    private String local;
    private String vendedor;
    private List<VentaDetalleDto> detalles;

    public VentaDto() {
    }

    public VentaDto(Venta venta) {
        this.idVenta = venta.getIdVenta();
        this.fecha = venta.getFecha();
        this.total = venta.getTotal();
        this.metodoPago = venta.getMetodoPago();
        this.estadoPago = venta.getEstadoPago();
        this.devuelta = venta.isDevuelta();
        this.devolucion = venta.getDevolucion() != null
                ? new DevolucionDto(venta.getDevolucion())
                : null;

        Usuario local = venta.getEmpleado();
        Usuario quienVendio = venta.getVendedorEfectivo();

        this.idEmpleado = local != null ? local.getIdUsuario() : null;
        this.idVendedor = quienVendio != null ? quienVendio.getIdUsuario() : null;
        this.local = nombre(local);
        this.vendedor = nombre(quienVendio);

        this.detalles = venta.getDetalles()
                .stream()
                .map(VentaDetalleDto::new)
                .toList();
    }

    private static String nombre(Usuario usuario) {
        if (usuario == null) {
            return null;
        }
        return usuario.getNombreEmpresa() != null
                && !usuario.getNombreEmpresa().isBlank()
                        ? usuario.getNombreEmpresa()
                        : usuario.getCorreo();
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

    public String getMetodoPago() {
        return metodoPago;
    }

    public void setMetodoPago(String metodoPago) {
        this.metodoPago = metodoPago;
    }

    public String getEstadoPago() {
        return estadoPago;
    }

    public void setEstadoPago(String estadoPago) {
        this.estadoPago = estadoPago;
    }

    public boolean isDevuelta() {
        return devuelta;
    }

    public void setDevuelta(boolean devuelta) {
        this.devuelta = devuelta;
    }

    public DevolucionDto getDevolucion() {
        return devolucion;
    }

    public void setDevolucion(DevolucionDto devolucion) {
        this.devolucion = devolucion;
    }

    public Integer getIdEmpleado() {
        return idEmpleado;
    }

    public void setIdEmpleado(Integer idEmpleado) {
        this.idEmpleado = idEmpleado;
    }

    public Integer getIdVendedor() {
        return idVendedor;
    }

    public void setIdVendedor(Integer idVendedor) {
        this.idVendedor = idVendedor;
    }

    public String getVendedor() {
        return vendedor;
    }

    public void setVendedor(String vendedor) {
        this.vendedor = vendedor;
    }

    public String getLocal() {
        return local;
    }

    public void setLocal(String local) {
        this.local = local;
    }

    public List<VentaDetalleDto> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<VentaDetalleDto> detalles) {
        this.detalles = detalles;
    }
}
