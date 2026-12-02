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
 * Orden de pago de una suscripción y su estado en la pasarela.
 *
 * <p>Guarda una copia de los días, el valor y el IVA del plan al momento de
 * la compra: si después se cambia el precio del plan, el histórico sigue
 * mostrando lo que realmente se cobró.</p>
 *
 * <p>La referencia es la llave de idempotencia: un mismo pago no puede sumar
 * días dos veces, así Wompi repita el evento o el usuario recargue la
 * página.</p>
 */
@Entity
@Table(name = "pagos_suscripcion")
public class PagoSuscripcion {

    public static final String ESTADO_PENDIENTE = "PENDIENTE";
    public static final String ESTADO_APROBADO = "APROBADO";
    public static final String ESTADO_RECHAZADO = "RECHAZADO";
    public static final String ESTADO_ANULADO = "ANULADO";
    public static final String ESTADO_ERROR = "ERROR";

    /** Compra de días de membresía. */
    public static final String TIPO_SUSCRIPCION = "SUSCRIPCION";

    /** Compra de locales adicionales. */
    public static final String TIPO_LOCALES = "LOCALES";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pago")
    private Integer idPago;

    /** Empresa que paga y recibe los días. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empresa", nullable = false)
    private Usuario empresa;

    /** Plan comprado. Puede quedar nulo si el plan se eliminó después. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_plan")
    private PlanSuscripcion plan;

    /** SUSCRIPCION o LOCALES. Define qué se aplica al aprobarse el pago. */
    @Column(name = "tipo", nullable = false, length = 20)
    private String tipo = TIPO_SUSCRIPCION;

    /** Paquete de locales comprado (solo si el tipo es LOCALES). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_plan_local")
    private PlanLocal planLocal;

    /** Locales que suma este pago (0 en una compra de días). */
    @Column(name = "locales", nullable = false)
    private int locales;

    /** Referencia única enviada a Wompi. */
    @Column(name = "referencia", nullable = false, length = 64)
    private String referencia;

    @Column(name = "proveedor", nullable = false, length = 20)
    private String proveedor = "WOMPI";

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = ESTADO_PENDIENTE;

    @Column(name = "valor", nullable = false, precision = 14, scale = 2)
    private BigDecimal valor;

    @Column(name = "moneda", nullable = false, length = 3)
    private String moneda = "COP";

    /** Días copiados del plan al crear la orden. */
    @Column(name = "dias", nullable = false)
    private Integer dias;

    @Column(name = "iva_porcentaje", nullable = false, precision = 5, scale = 2)
    private BigDecimal ivaPorcentaje = BigDecimal.ZERO;

    @Column(name = "correo", length = 120)
    private String correo;

    /** Id de la transacción en Wompi. */
    @Column(name = "id_transaccion", length = 80)
    private String idTransaccion;

    /** PSE, CARD, NEQUI, BANCOLOMBIA... según lo que reporte Wompi. */
    @Column(name = "metodo_pago", length = 30)
    private String metodoPago;

    @Column(name = "fecha_creacion", insertable = false, updatable = false)
    private OffsetDateTime fechaCreacion;

    @Column(name = "fecha_actualizacion")
    private OffsetDateTime fechaActualizacion;

    @Column(name = "fecha_pago")
    private OffsetDateTime fechaPago;

    /** Fecha de fin de suscripción antes y después de aplicar el pago. */
    @Column(name = "fecha_fin_anterior")
    private OffsetDateTime fechaFinAnterior;

    @Column(name = "fecha_fin_nueva")
    private OffsetDateTime fechaFinNueva;

    /** Último evento recibido de la pasarela, para auditoría. */
    @Column(name = "detalle", columnDefinition = "text")
    private String detalle;

    public PagoSuscripcion() {
    }

    public boolean estaAprobado() {
        return ESTADO_APROBADO.equals(estado);
    }

    public Integer getIdPago() {
        return idPago;
    }

    public void setIdPago(Integer idPago) {
        this.idPago = idPago;
    }

    public Usuario getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Usuario empresa) {
        this.empresa = empresa;
    }

    public PlanSuscripcion getPlan() {
        return plan;
    }

    public void setPlan(PlanSuscripcion plan) {
        this.plan = plan;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public PlanLocal getPlanLocal() {
        return planLocal;
    }

    public void setPlanLocal(PlanLocal planLocal) {
        this.planLocal = planLocal;
    }

    public int getLocales() {
        return locales;
    }

    public void setLocales(int locales) {
        this.locales = locales;
    }

    public String getReferencia() {
        return referencia;
    }

    public void setReferencia(String referencia) {
        this.referencia = referencia;
    }

    public String getProveedor() {
        return proveedor;
    }

    public void setProveedor(String proveedor) {
        this.proveedor = proveedor;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    public String getMoneda() {
        return moneda;
    }

    public void setMoneda(String moneda) {
        this.moneda = moneda;
    }

    public Integer getDias() {
        return dias;
    }

    public void setDias(Integer dias) {
        this.dias = dias;
    }

    public BigDecimal getIvaPorcentaje() {
        return ivaPorcentaje;
    }

    public void setIvaPorcentaje(BigDecimal ivaPorcentaje) {
        this.ivaPorcentaje = ivaPorcentaje != null
                ? ivaPorcentaje
                : BigDecimal.ZERO;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }

    public String getIdTransaccion() {
        return idTransaccion;
    }

    public void setIdTransaccion(String idTransaccion) {
        this.idTransaccion = idTransaccion;
    }

    public String getMetodoPago() {
        return metodoPago;
    }

    public void setMetodoPago(String metodoPago) {
        this.metodoPago = metodoPago;
    }

    public OffsetDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public OffsetDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }

    public void setFechaActualizacion(OffsetDateTime fechaActualizacion) {
        this.fechaActualizacion = fechaActualizacion;
    }

    public OffsetDateTime getFechaPago() {
        return fechaPago;
    }

    public void setFechaPago(OffsetDateTime fechaPago) {
        this.fechaPago = fechaPago;
    }

    public OffsetDateTime getFechaFinAnterior() {
        return fechaFinAnterior;
    }

    public void setFechaFinAnterior(OffsetDateTime fechaFinAnterior) {
        this.fechaFinAnterior = fechaFinAnterior;
    }

    public OffsetDateTime getFechaFinNueva() {
        return fechaFinNueva;
    }

    public void setFechaFinNueva(OffsetDateTime fechaFinNueva) {
        this.fechaFinNueva = fechaFinNueva;
    }

    public String getDetalle() {
        return detalle;
    }

    public void setDetalle(String detalle) {
        this.detalle = detalle;
    }
}
