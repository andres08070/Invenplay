package com.invenplay.demo.BD;

/**
 * Datos que envía el dashboard para registrar una venta.
 */
public class VentaRequest {

    private Integer idUsuario;
    private java.util.List<VentaItemRequest> items;

    public VentaRequest() {
    }

    public Integer getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(Integer idUsuario) {
        this.idUsuario = idUsuario;
    }

    public java.util.List<VentaItemRequest> getItems() {
        return items;
    }

    public void setItems(java.util.List<VentaItemRequest> items) {
        this.items = items;
    }
}
