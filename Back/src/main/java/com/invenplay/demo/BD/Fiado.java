package com.invenplay.demo.BD;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Venta fiada: el producto sale del inventario pero el dinero se cobra
 * después. Guarda quién pidió que le fíen y el estado de la deuda.
 */
@Entity
@Table(name = "fiados")
public class Fiado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_fiado")
    private Integer idFiado;

    /** Empresa dueña de la deuda. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    /** Local (empleado) al que pertenece la deuda. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empleado", nullable = false)
    private Usuario empleado;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_venta", nullable = false, unique = true)
    private Venta venta;

    /** Cuenta que registró la venta fiada (empleado o vendedor). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_vendedor")
    private Usuario vendedor;

    @Column(name = "deudor_nombre", nullable = false, length = 120)
    private String deudorNombre;

    @Column(name = "deudor_documento", length = 30)
    private String deudorDocumento;

    @Column(name = "deudor_telefono", length = 30)
    private String deudorTelefono;

    @Column(name = "nota", length = 300)
    private String nota;

    @Column(name = "monto", nullable = false, precision = 14, scale = 2)
    private BigDecimal monto = BigDecimal.ZERO;

    /** Total abonado hasta ahora. El saldo es {@code monto - montoPagado}. */
    @Column(name = "monto_pagado", nullable = false, precision = 14, scale = 2)
    private BigDecimal montoPagado = BigDecimal.ZERO;

    @Column(name = "fecha", nullable = false)
    private OffsetDateTime fecha;

    @Column(name = "fecha_vencimiento")
    private OffsetDateTime fechaVencimiento;

    /** PENDIENTE o PAGADO. */
    @Column(name = "estado", nullable = false, length = 12)
    private String estado = "PENDIENTE";

    @Column(name = "fecha_pago")
    private OffsetDateTime fechaPago;

    /** FISICO o DIGITAL cuando se paga. */
    @Column(name = "medio_pago", length = 10)
    private String medioPago;

    public Fiado() {
    }

    public Integer getIdFiado() {
        return idFiado;
    }

    public void setIdFiado(Integer idFiado) {
        this.idFiado = idFiado;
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

    public Venta getVenta() {
        return venta;
    }

    public void setVenta(Venta venta) {
        this.venta = venta;
    }

    public Usuario getVendedor() {
        return vendedor;
    }

    public void setVendedor(Usuario vendedor) {
        this.vendedor = vendedor;
    }

    public String getDeudorNombre() {
        return deudorNombre;
    }

    public void setDeudorNombre(String deudorNombre) {
        this.deudorNombre = deudorNombre;
    }

    public String getDeudorDocumento() {
        return deudorDocumento;
    }

    public void setDeudorDocumento(String deudorDocumento) {
        this.deudorDocumento = deudorDocumento;
    }

    public String getDeudorTelefono() {
        return deudorTelefono;
    }

    public void setDeudorTelefono(String deudorTelefono) {
        this.deudorTelefono = deudorTelefono;
    }

    public String getNota() {
        return nota;
    }

    public void setNota(String nota) {
        this.nota = nota;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public void setMonto(BigDecimal monto) {
        this.monto = monto;
    }

    public BigDecimal getMontoPagado() {
        return montoPagado;
    }

    public void setMontoPagado(BigDecimal montoPagado) {
        this.montoPagado = montoPagado;
    }

    public OffsetDateTime getFecha() {
        return fecha;
    }

    public void setFecha(OffsetDateTime fecha) {
        this.fecha = fecha;
    }

    public OffsetDateTime getFechaVencimiento() {
        return fechaVencimiento;
    }

    public void setFechaVencimiento(OffsetDateTime fechaVencimiento) {
        this.fechaVencimiento = fechaVencimiento;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public OffsetDateTime getFechaPago() {
        return fechaPago;
    }

    public void setFechaPago(OffsetDateTime fechaPago) {
        this.fechaPago = fechaPago;
    }

    public String getMedioPago() {
        return medioPago;
    }

    public void setMedioPago(String medioPago) {
        this.medioPago = medioPago;
    }
}
