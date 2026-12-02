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
 * Licencia de locales comprada por una empresa.
 *
 * <p>Cada compra crea una licencia con su fecha de fin (30 días por defecto).
 * La empresa puede tener tantos locales como licencias vigentes, más el local
 * que incluye la membresía.</p>
 */
@Entity
@Table(name = "licencias_local")
public class LicenciaLocal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_licencia")
    private Integer idLicencia;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empresa", nullable = false)
    private Usuario empresa;

    /** Locales que cubre esta licencia. */
    @Column(name = "locales", nullable = false)
    private int locales;

    @Column(name = "fecha_inicio", nullable = false)
    private OffsetDateTime fechaInicio;

    @Column(name = "fecha_fin", nullable = false)
    private OffsetDateTime fechaFin;

    /** Pago que generó la licencia (queda nulo si se borra el pago). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_pago")
    private PagoSuscripcion pago;

    @Column(name = "fecha_creacion", insertable = false, updatable = false)
    private OffsetDateTime fechaCreacion;

    public LicenciaLocal() {
    }

    public Integer getIdLicencia() {
        return idLicencia;
    }

    public Usuario getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Usuario empresa) {
        this.empresa = empresa;
    }

    public int getLocales() {
        return locales;
    }

    public void setLocales(int locales) {
        this.locales = locales;
    }

    public OffsetDateTime getFechaInicio() {
        return fechaInicio;
    }

    public void setFechaInicio(OffsetDateTime fechaInicio) {
        this.fechaInicio = fechaInicio;
    }

    public OffsetDateTime getFechaFin() {
        return fechaFin;
    }

    public void setFechaFin(OffsetDateTime fechaFin) {
        this.fechaFin = fechaFin;
    }

    public PagoSuscripcion getPago() {
        return pago;
    }

    public void setPago(PagoSuscripcion pago) {
        this.pago = pago;
    }

    public OffsetDateTime getFechaCreacion() {
        return fechaCreacion;
    }
}
