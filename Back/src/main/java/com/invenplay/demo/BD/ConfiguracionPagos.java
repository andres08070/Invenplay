package com.invenplay.demo.BD;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/**
 * Configuración de la pasarela de pagos que el administrador edita desde su
 * panel (una sola fila, id = 1).
 *
 * <p>Las llaves se guardan cifradas; ver {@code CifradorSecretos}. Si la fila
 * no existe, la aplicación usa las variables de entorno.</p>
 */
@Entity
@Table(name = "configuracion_pagos")
public class ConfiguracionPagos {

    public static final int FILA_UNICA = 1;

    @Id
    @Column(name = "id_configuracion", nullable = false)
    private Integer idConfiguracion = FILA_UNICA;

    /** PRUEBAS o PRODUCCION. Define la URL del API de Wompi. */
    @Column(name = "ambiente", nullable = false, length = 10)
    private String ambiente = "PRUEBAS";

    @Column(name = "llave_publica", columnDefinition = "text")
    private String llavePublica;

    @Column(name = "secreto_integridad", columnDefinition = "text")
    private String secretoIntegridad;

    @Column(name = "secreto_eventos", columnDefinition = "text")
    private String secretoEventos;

    @Column(name = "llave_privada", columnDefinition = "text")
    private String llavePrivada;

    /** A dónde vuelve el cliente después de pagar. */
    @Column(name = "url_retorno", length = 255)
    private String urlRetorno;

    @Column(name = "vigencia_minutos", nullable = false)
    private int vigenciaMinutos = 30;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actualizado_por")
    private Usuario actualizadoPor;

    @Column(name = "fecha_actualizacion")
    private OffsetDateTime fechaActualizacion;

    public ConfiguracionPagos() {
    }

    public Integer getIdConfiguracion() {
        return idConfiguracion;
    }

    public void setIdConfiguracion(Integer idConfiguracion) {
        this.idConfiguracion = idConfiguracion;
    }

    public String getAmbiente() {
        return ambiente;
    }

    public void setAmbiente(String ambiente) {
        this.ambiente = ambiente;
    }

    public String getLlavePublica() {
        return llavePublica;
    }

    public void setLlavePublica(String llavePublica) {
        this.llavePublica = llavePublica;
    }

    public String getSecretoIntegridad() {
        return secretoIntegridad;
    }

    public void setSecretoIntegridad(String secretoIntegridad) {
        this.secretoIntegridad = secretoIntegridad;
    }

    public String getSecretoEventos() {
        return secretoEventos;
    }

    public void setSecretoEventos(String secretoEventos) {
        this.secretoEventos = secretoEventos;
    }

    public String getLlavePrivada() {
        return llavePrivada;
    }

    public void setLlavePrivada(String llavePrivada) {
        this.llavePrivada = llavePrivada;
    }

    public String getUrlRetorno() {
        return urlRetorno;
    }

    public void setUrlRetorno(String urlRetorno) {
        this.urlRetorno = urlRetorno;
    }

    public int getVigenciaMinutos() {
        return vigenciaMinutos;
    }

    public void setVigenciaMinutos(int vigenciaMinutos) {
        this.vigenciaMinutos = vigenciaMinutos;
    }

    public Usuario getActualizadoPor() {
        return actualizadoPor;
    }

    public void setActualizadoPor(Usuario actualizadoPor) {
        this.actualizadoPor = actualizadoPor;
    }

    public OffsetDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }

    public void setFechaActualizacion(OffsetDateTime fechaActualizacion) {
        this.fechaActualizacion = fechaActualizacion;
    }
}
