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

import java.time.OffsetDateTime;

/**
 * Constancia de que una cuenta aceptó los términos y la política de datos al
 * registrarse. Se guarda con la versión de cada documento y la IP, para poder
 * demostrar el consentimiento (Ley 1581 de 2012).
 */
@Entity
@Table(name = "aceptaciones_legales")
public class AceptacionLegal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_aceptacion")
    private Integer idAceptacion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "correo", nullable = false, length = 120)
    private String correo;

    @Column(name = "version_terminos", nullable = false, length = 20)
    private String versionTerminos;

    @Column(name = "version_privacidad", nullable = false, length = 20)
    private String versionPrivacidad;

    @Column(name = "fecha", insertable = false, updatable = false)
    private OffsetDateTime fecha;

    /** IP desde la que se aceptó (IPv4 o IPv6). */
    @Column(name = "ip", length = 45)
    private String ip;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    public AceptacionLegal() {
    }

    public Integer getIdAceptacion() {
        return idAceptacion;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }

    public String getVersionTerminos() {
        return versionTerminos;
    }

    public void setVersionTerminos(String versionTerminos) {
        this.versionTerminos = versionTerminos;
    }

    public String getVersionPrivacidad() {
        return versionPrivacidad;
    }

    public void setVersionPrivacidad(String versionPrivacidad) {
        this.versionPrivacidad = versionPrivacidad;
    }

    public OffsetDateTime getFecha() {
        return fecha;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }
}
