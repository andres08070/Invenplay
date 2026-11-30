package com.invenplay.demo.BD;

/**
 * Datos que captura el dashboard al registrar una devolución total.
 */
public class DevolucionRequest {

    private String devueltoPor;
    private String documento;
    private String motivo;
    private String metodoReembolso;

    public DevolucionRequest() {
    }

    public String getDevueltoPor() {
        return devueltoPor;
    }

    public void setDevueltoPor(String devueltoPor) {
        this.devueltoPor = devueltoPor;
    }

    public String getDocumento() {
        return documento;
    }

    public void setDocumento(String documento) {
        this.documento = documento;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public String getMetodoReembolso() {
        return metodoReembolso;
    }

    public void setMetodoReembolso(String metodoReembolso) {
        this.metodoReembolso = metodoReembolso;
    }
}
