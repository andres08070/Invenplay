package com.invenplay.demo.BD;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Devolución total de una venta. Guarda quién devuelve el producto, el
 * motivo, el medio por el que se reembolsó el dinero y el usuario que
 * procesó la devolución.
 */
@Entity
@Table(name = "devoluciones")
public class DevolucionVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_devolucion")
    private Integer idDevolucion;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_venta", nullable = false, unique = true)
    private Venta venta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado", nullable = false)
    private Usuario empleado;

    /** Cuenta que procesó la devolución (empresa, empleado o vendedor). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_vendedor")
    private Usuario vendedor;

    /** Persona externa que devuelve el producto. */
    @Column(name = "devuelto_por", nullable = false, length = 120)
    private String devueltoPor;

    @Column(name = "documento", length = 30)
    private String documento;

    @Column(name = "motivo", nullable = false, length = 300)
    private String motivo;

    /** FISICO, DIGITAL o SIN_REEMBOLSO. */
    @Column(name = "metodo_reembolso", nullable = false, length = 15)
    private String metodoReembolso;

    @Column(name = "monto", nullable = false, precision = 14, scale = 2)
    private BigDecimal monto = BigDecimal.ZERO;

    @Column(name = "fecha", nullable = false)
    private OffsetDateTime fecha;

    public DevolucionVenta() {
    }

    public Integer getIdDevolucion() {
        return idDevolucion;
    }

    public void setIdDevolucion(Integer idDevolucion) {
        this.idDevolucion = idDevolucion;
    }

    public Venta getVenta() {
        return venta;
    }

    public void setVenta(Venta venta) {
        this.venta = venta;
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

    public Usuario getVendedor() {
        return vendedor;
    }

    public void setVendedor(Usuario vendedor) {
        this.vendedor = vendedor;
    }

    public String getDevueltoPor() {
        return devueltoPor;
    }

    public void setDevueltoPor(String devueltoPor) {
        this.devueltoPor = devueltoPor;
    }

    public String getDocumento() {
        return documento;
    }

    public void setDocumento(String documento) {
        this.documento = documento;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public String getMetodoReembolso() {
        return metodoReembolso;
    }

    public void setMetodoReembolso(String metodoReembolso) {
        this.metodoReembolso = metodoReembolso;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public void setMonto(BigDecimal monto) {
        this.monto = monto;
    }

    public OffsetDateTime getFecha() {
        return fecha;
    }

    public void setFecha(OffsetDateTime fecha) {
        this.fecha = fecha;
    }
}
