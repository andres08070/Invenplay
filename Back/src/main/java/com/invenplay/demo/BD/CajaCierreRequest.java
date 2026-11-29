package com.invenplay.demo.BD;

import java.math.BigDecimal;

/** Dinero contado al cerrar una caja. */
public class CajaCierreRequest {

    private BigDecimal contadoFisico;
    private BigDecimal contadoDigital;
    private String notas;

    public BigDecimal getContadoFisico() {
        return contadoFisico;
    }

    public void setContadoFisico(BigDecimal contadoFisico) {
        this.contadoFisico = contadoFisico;
    }

    public BigDecimal getContadoDigital() {
        return contadoDigital;
    }

    public void setContadoDigital(BigDecimal contadoDigital) {
        this.contadoDigital = contadoDigital;
    }

    public String getNotas() {
        return notas;
    }

    public void setNotas(String notas) {
        this.notas = notas;
    }
}
