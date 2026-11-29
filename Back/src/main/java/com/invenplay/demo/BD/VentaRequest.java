package com.invenplay.demo.BD;

/**
 * Datos que envía el dashboard para registrar una venta.
 */
public class VentaRequest {

    private Integer idUsuario;
    // Usuario de la sesión que registra la venta (empleado o empresa).
    private Integer idUsuarioActual;
    private java.util.List<VentaItemRequest> items;
    // EFECTIVO, DIGITAL o FIADO.
    private String metodoPago;
    // Solo cuando metodoPago = FIADO.
    private FiadoRequest fiado;

    public VentaRequest() {
    }

    public Integer getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Integer idUsuario) {
        this.idUsuario = idUsuario;
    }

    public Integer getIdUsuarioActual() {
        return idUsuarioActual;
    }

    public void setIdUsuarioActual(Integer idUsuarioActual) {
        this.idUsuarioActual = idUsuarioActual;
    }

    public java.util.List<VentaItemRequest> getItems() {
        return items;
    }

    public void setItems(java.util.List<VentaItemRequest> items) {
        this.items = items;
    }

    public String getMetodoPago() {
        return metodoPago;
    }

    public void setMetodoPago(String metodoPago) {
        this.metodoPago = metodoPago;
    }

    public FiadoRequest getFiado() {
        return fiado;
    }

    public void setFiado(FiadoRequest fiado) {
        this.fiado = fiado;
    }
}
