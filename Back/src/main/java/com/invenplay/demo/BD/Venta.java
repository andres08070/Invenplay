package com.invenplay.demo.BD;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Cabecera de una venta. El detalle guarda una copia de los datos del
 * producto para conservar el historial aunque el producto cambie.
 *
 * <p>La venta pertenece a la <b>empresa</b> ({@link #usuario}) y el
 * <b>local</b> que la registró queda en {@link #empleado}. Es la misma
 * separación que usa {@link Inventario}: la empresa es dueña de los datos
 * y el empleado solo opera su local.</p>
 */
@Entity
@Table(name = "ventas")
public class Venta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_venta")
    private Integer idVenta;

    /**
     * Empresa dueña de la venta (cuenta con rol Empresa).
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    /**
     * Local (empleado) que registró la venta. Es NULL en las ventas
     * históricas anteriores a esta separación: en esas ventas el vendedor
     * quedó guardado en {@link #usuario} y se sigue leyendo de ahí.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empleado")
    private Usuario empleado;

    @Column(name = "total", nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(name = "fecha", nullable = false)
    private OffsetDateTime fecha;

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("idDetalle ASC")
    private List<VentaDetalle> detalles = new ArrayList<>();

    public Venta() {
    }

    public Integer getIdVenta() {
        return idVenta;
    }

    public void setIdVenta(Integer idVenta) {
        this.idVenta = idVenta;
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

    /**
     * Local que realizó la venta. En las ventas históricas, anteriores a la
     * separación empresa/empleado, el vendedor se guardó como dueño
     * ({@link #usuario}); por eso se devuelve ese usuario cuando no hay
     * empleado. Devuelve {@code null} si no se puede identificar.
     */
    public Usuario getVendedor() {
        if (empleado != null) {
            return empleado;
        }
        return usuario != null && usuario.getEmpresa() != null ? usuario : null;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }

    public OffsetDateTime getFecha() {
        return fecha;
    }

    public void setFecha(OffsetDateTime fecha) {
        this.fecha = fecha;
    }

    public List<VentaDetalle> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<VentaDetalle> detalles) {
        this.detalles = detalles;
    }

    public void agregarDetalle(VentaDetalle detalle) {
        detalle.setVenta(this);
        this.detalles.add(detalle);
    }
}
