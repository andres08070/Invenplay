package com.invenplay.demo.BD;

import java.time.OffsetDateTime;

/**
 * Datos de quien pide que le fíen una venta.
 */
public class FiadoRequest {

    private String deudorNombre;
    private String deudorDocumento;
    private String deudorTelefono;
    private String nota;
    private OffsetDateTime fechaVencimiento;

    public String getDeudorNombre() {
        return deudorNombre;
    }

    public void setDeudorNombre(String deudorNombre) {
        this.deudorNombre = deudorNombre;
    }

    public String getDeudorDocumento() {
        return deudorDocumento;
    }

    public void setDeudorDocumento(String deudorDocumento) {
        this.deudorDocumento = deudorDocumento;
    }

    public String getDeudorTelefono() {
        return deudorTelefono;
    }

    public void setDeudorTelefono(String deudorTelefono) {
        this.deudorTelefono = deudorTelefono;
    }

    public String getNota() {
        return nota;
    }

    public void setNota(String nota) {
        this.nota = nota;
    }

    public OffsetDateTime getFechaVencimiento() {
        return fechaVencimiento;
    }

    public void setFechaVencimiento(OffsetDateTime fechaVencimiento) {
        this.fechaVencimiento = fechaVencimiento;
    }
}
