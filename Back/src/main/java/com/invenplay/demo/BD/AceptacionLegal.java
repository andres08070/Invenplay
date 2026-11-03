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
 * Evidencia de la aceptación de los documentos legales al crear una cuenta.
 * Guarda fecha, versiones, correo, IP y navegador del usuario.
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

    @Column(name = "fecha", nullable = false)
    private OffsetDateTime fecha;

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

    public void setFecha(OffsetDateTime fecha) {
        this.fecha = fecha;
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
