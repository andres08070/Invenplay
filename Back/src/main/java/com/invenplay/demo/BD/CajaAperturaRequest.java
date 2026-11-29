package com.invenplay.demo.BD;

import java.math.BigDecimal;

/** Fondo inicial con el que se abre una caja. */
public class CajaAperturaRequest {

    private BigDecimal fondoFisico;
    private BigDecimal fondoDigital;

    public BigDecimal getFondoFisico() {
        return fondoFisico;
    }

    public void setFondoFisico(BigDecimal fondoFisico) {
        this.fondoFisico = fondoFisico;
    }

    public BigDecimal getFondoDigital() {
        return fondoDigital;
    }

    public void setFondoDigital(BigDecimal fondoDigital) {
        this.fondoDigital = fondoDigital;
    }
}
