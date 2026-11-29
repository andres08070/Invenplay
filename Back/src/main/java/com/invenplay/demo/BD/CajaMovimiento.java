package com.invenplay.demo.BD;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Movimiento de caja de un local (empleado).
 *
 * <p>{@code monto} es un valor con signo: positivo para entradas (venta,
 * pago de fiado, ingreso) y negativo para salidas (retiro). El saldo de la
 * caja se obtiene sumando los movimientos por {@link #medio}.</p>
 */
@Entity
@Table(name = "caja_movimientos")
public class CajaMovimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_movimiento")
    private Integer idMovimiento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    /** Local (empleado) dueño de la caja. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado", nullable = false)
    private Usuario empleado;

    /** Venta que originó el movimiento (puede ser NULL en ajustes manuales). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_venta")
    private Venta venta;

    /** Sesión de caja a la que pertenece el movimiento. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sesion")
    private CajaSesion sesion;

    /** VENTA, PAGO_FIADO, INGRESO o RETIRO. */
    @Column(name = "tipo", nullable = false, length = 20)
    private String tipo;

    /** FISICO o DIGITAL. */
    @Column(name = "medio", nullable = false, length = 10)
    private String medio;

    @Column(name = "monto", nullable = false, precision = 14, scale = 2)
    private BigDecimal monto = BigDecimal.ZERO;

    @Column(name = "descripcion", length = 200)
    private String descripcion;

    @Column(name = "fecha", nullable = false)
    private OffsetDateTime fecha;

    public CajaMovimiento() {
    }

    public Integer getIdMovimiento() {
        return idMovimiento;
    }

    public void setIdMovimiento(Integer idMovimiento) {
        this.idMovimiento = idMovimiento;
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

    public CajaSesion getSesion() {
        return sesion;
    }

    public void setSesion(CajaSesion sesion) {
        this.sesion = sesion;
    }

    public Venta getVenta() {
        return venta;
    }

    public void setVenta(Venta venta) {
        this.venta = venta;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getMedio() {
        return medio;
    }

    public void setMedio(String medio) {
        this.medio = medio;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public void setMonto(BigDecimal monto) {
        this.monto = monto;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public OffsetDateTime getFecha() {
        return fecha;
    }

    public void setFecha(OffsetDateTime fecha) {
        this.fecha = fecha;
    }
}
