package com.invenplay.demo.BD;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;

/**
 * Paquete de locales adicionales que una empresa puede comprar.
 *
 * <p>La membresía incluye 1 local. Cada paquete suma cupos
 * ({@code usuarios.locales_extra}) y la empresa puede crear un local por
 * cupo. El precio lo administra el panel.</p>
 */
@Entity
@Table(name = "planes_local")
public class PlanLocal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_plan_local")
    private Integer idPlanLocal;

    /** Cuántos locales agrega el paquete. */
    @Column(name = "locales", nullable = false)
    private Integer locales;

    /** Días que dura la licencia (30 = mensual). */
    @Column(name = "dias", nullable = false)
    private int dias = 30;

    @Column(name = "precio", nullable = false, precision = 14, scale = 2)
    private BigDecimal precio;

    @Column(name = "descripcion", length = 120)
    private String descripcion;

    @Column(name = "etiqueta", length = 40)
    private String etiqueta;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "orden", nullable = false)
    private int orden;

    @Column(name = "fecha_actualizacion", insertable = false, updatable = false)
    private OffsetDateTime fechaActualizacion;

    public PlanLocal() {
    }

    /** Precio por local, para comparar los paquetes en pantalla. */
    public BigDecimal getPrecioLocal() {
        if (locales == null || locales <= 0 || precio == null) {
            return BigDecimal.ZERO;
        }
        return precio.divide(BigDecimal.valueOf(locales), 2, RoundingMode.HALF_UP);
    }

    public Integer getIdPlanLocal() {
        return idPlanLocal;
    }

    public Integer getLocales() {
        return locales;
    }

    public void setLocales(Integer locales) {
        this.locales = locales;
    }

    public int getDias() {
        return dias;
    }

    public void setDias(int dias) {
        this.dias = dias;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public void setEtiqueta(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public int getOrden() {
        return orden;
    }

    public void setOrden(int orden) {
        this.orden = orden;
    }
}
