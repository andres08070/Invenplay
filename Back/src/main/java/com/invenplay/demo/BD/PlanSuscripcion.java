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
 * Paquete de días que una empresa puede comprar para su suscripción.
 *
 * <p>El precio vive en la base de datos y no en el código: el administrador
 * lo edita desde su panel, así que cambiar una tarifa no exige volver a
 * compilar ni reiniciar la aplicación.</p>
 */
@Entity
@Table(name = "planes_suscripcion")
public class PlanSuscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_plan")
    private Integer idPlan;

    /** Días que suma el plan. */
    @Column(name = "dias", nullable = false)
    private Integer dias;

    /** Valor total a cobrar, en pesos. */
    @Column(name = "precio", nullable = false, precision = 14, scale = 2)
    private BigDecimal precio;

    /**
     * Porcentaje de IVA que ya está incluido en el precio. Es informativo:
     * no se suma al valor cobrado, solo se le informa a Wompi para el
     * detalle de impuestos y se muestra al cliente.
     */
    @Column(name = "iva_porcentaje", nullable = false, precision = 5, scale = 2)
    private BigDecimal ivaPorcentaje = BigDecimal.ZERO;

    /** Texto corto para la tarjeta: "1 mes", "3 meses", "1 año". */
    @Column(name = "descripcion", length = 120)
    private String descripcion;

    /** Distintivo opcional: "Mensual", "Mejor precio". */
    @Column(name = "etiqueta", length = 40)
    private String etiqueta;

    /**
     * Plan en promoción. La tarjeta se resalta con un borde especial y el
     * distintivo "En promoción" en la web y en los paneles.
     */
    @Column(name = "promocion", nullable = false)
    private boolean promocion;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    /** Orden en que se muestran las tarjetas. */
    @Column(name = "orden", nullable = false)
    private int orden;

    @Column(name = "fecha_actualizacion", insertable = false, updatable = false)
    private OffsetDateTime fechaActualizacion;

    public PlanSuscripcion() {
    }

    /** Precio por día, para comparar los paquetes en pantalla. */
    public BigDecimal getPrecioDia() {
        if (dias == null || dias <= 0 || precio == null) {
            return BigDecimal.ZERO;
        }
        return precio.divide(BigDecimal.valueOf(dias), 2, RoundingMode.HALF_UP);
    }

    public Integer getIdPlan() {
        return idPlan;
    }

    public void setIdPlan(Integer idPlan) {
        this.idPlan = idPlan;
    }

    public Integer getDias() {
        return dias;
    }

    public void setDias(Integer dias) {
        this.dias = dias;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public BigDecimal getIvaPorcentaje() {
        return ivaPorcentaje;
    }

    public void setIvaPorcentaje(BigDecimal ivaPorcentaje) {
        this.ivaPorcentaje = ivaPorcentaje != null
                ? ivaPorcentaje
                : BigDecimal.ZERO;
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

    public boolean isPromocion() {
        return promocion;
    }

    public void setPromocion(boolean promocion) {
        this.promocion = promocion;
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

    public OffsetDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }
}
