package com.invenplay.demo.BD;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Una jornada o turno de caja de un local. Al abrir se guarda el fondo
 * inicial; al cerrar se congelan los saldos esperados, contados y la
 * diferencia.
 */
@Entity
@Table(name = "caja_sesiones")
public class CajaSesion {

    public static final String ESTADO_ABIERTA = "ABIERTA";
    public static final String ESTADO_CERRADA = "CERRADA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_sesion")
    private Integer idSesion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado", nullable = false)
    private Usuario empleado;

    @Column(name = "estado", nullable = false, length = 12)
    private String estado = ESTADO_ABIERTA;

    @Column(name = "fecha_apertura", nullable = false)
    private OffsetDateTime fechaApertura;

    @Column(name = "fecha_cierre")
    private OffsetDateTime fechaCierre;

    @Column(name = "saldo_inicial_fisico", nullable = false,
            precision = 14, scale = 2)
    private BigDecimal saldoInicialFisico = BigDecimal.ZERO;

    @Column(name = "saldo_inicial_digital", nullable = false,
            precision = 14, scale = 2)
    private BigDecimal saldoInicialDigital = BigDecimal.ZERO;

    @Column(name = "esperado_fisico", precision = 14, scale = 2)
    private BigDecimal esperadoFisico;

    @Column(name = "esperado_digital", precision = 14, scale = 2)
    private BigDecimal esperadoDigital;

    @Column(name = "contado_fisico", precision = 14, scale = 2)
    private BigDecimal contadoFisico;

    @Column(name = "contado_digital", precision = 14, scale = 2)
    private BigDecimal contadoDigital;

    @Column(name = "diferencia_fisico", precision = 14, scale = 2)
    private BigDecimal diferenciaFisico;

    @Column(name = "diferencia_digital", precision = 14, scale = 2)
    private BigDecimal diferenciaDigital;

    @Column(name = "notas", length = 300)
    private String notas;

    public Integer getIdSesion() {
        return idSesion;
    }

    public void setIdSesion(Integer idSesion) {
        this.idSesion = idSesion;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public Usuario getEmpleado() {
        return empleado;
    }

    public void setEmpleado(Usuario empleado) {
        this.empleado = empleado;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public OffsetDateTime getFechaApertura() {
        return fechaApertura;
    }

    public void setFechaApertura(OffsetDateTime fechaApertura) {
        this.fechaApertura = fechaApertura;
    }

    public OffsetDateTime getFechaCierre() {
        return fechaCierre;
    }

    public void setFechaCierre(OffsetDateTime fechaCierre) {
        this.fechaCierre = fechaCierre;
    }

    public BigDecimal getSaldoInicialFisico() {
        return saldoInicialFisico;
    }

    public void setSaldoInicialFisico(BigDecimal saldoInicialFisico) {
        this.saldoInicialFisico = saldoInicialFisico;
    }

    public BigDecimal getSaldoInicialDigital() {
        return saldoInicialDigital;
    }

    public void setSaldoInicialDigital(BigDecimal saldoInicialDigital) {
        this.saldoInicialDigital = saldoInicialDigital;
    }

    public BigDecimal getEsperadoFisico() {
        return esperadoFisico;
    }

    public void setEsperadoFisico(BigDecimal esperadoFisico) {
        this.esperadoFisico = esperadoFisico;
    }

    public BigDecimal getEsperadoDigital() {
        return esperadoDigital;
    }

    public void setEsperadoDigital(BigDecimal esperadoDigital) {
        this.esperadoDigital = esperadoDigital;
    }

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

    public BigDecimal getDiferenciaFisico() {
        return diferenciaFisico;
    }

    public void setDiferenciaFisico(BigDecimal diferenciaFisico) {
        this.diferenciaFisico = diferenciaFisico;
    }

    public BigDecimal getDiferenciaDigital() {
        return diferenciaDigital;
    }

    public void setDiferenciaDigital(BigDecimal diferenciaDigital) {
        this.diferenciaDigital = diferenciaDigital;
    }

    public String getNotas() {
        return notas;
    }

    public void setNotas(String notas) {
        this.notas = notas;
    }
}
