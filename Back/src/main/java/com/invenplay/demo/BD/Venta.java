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
     * Local (empleado) dueño del inventario del que salió la venta. Es NULL
     * en las ventas históricas anteriores a esta separación: en esas ventas
     * el vendedor quedó guardado en {@link #usuario} y se sigue leyendo de
     * ahí. Para una venta hecha por un vendedor, este campo es el empleado
     * del que depende.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empleado")
    private Usuario empleado;

    /**
     * Cuenta que registró la venta: el propio empleado o uno de sus
     * vendedores. NULL en las ventas históricas.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_vendedor")
    private Usuario vendedor;

    @Column(name = "total", nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    /** EFECTIVO, DIGITAL o FIADO. NULL en ventas históricas. */
    @Column(name = "metodo_pago", length = 10)
    private String metodoPago;

    /** PAGADA o PENDIENTE (fiado). */
    @Column(name = "estado_pago", nullable = false, length = 12)
    private String estadoPago = "PAGADA";

    /** Una venta devuelta no vuelve a contar como ingreso. */
    @Column(name = "devuelta", nullable = false)
    private boolean devuelta = false;

    @OneToOne(mappedBy = "venta", fetch = FetchType.LAZY)
    private DevolucionVenta devolucion;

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

    public Usuario getVendedor() {
        return vendedor;
    }

    public void setVendedor(Usuario vendedor) {
        this.vendedor = vendedor;
    }

    /**
     * Cuenta que se muestra como vendedora de la venta. Para las ventas
     * nuevas es {@link #vendedor} (el empleado o su vendedor); en las
     * históricas sin ese dato se usa el local y, si tampoco hay, el dueño
     * antiguo guardado en {@link #usuario}.
     */
    public Usuario getVendedorEfectivo() {
        if (vendedor != null) {
            return vendedor;
        }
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

    public String getMetodoPago() {
        return metodoPago;
    }

    public void setMetodoPago(String metodoPago) {
        this.metodoPago = metodoPago;
    }

    public String getEstadoPago() {
        return estadoPago;
    }

    public void setEstadoPago(String estadoPago) {
        this.estadoPago = estadoPago;
    }

    public boolean isDevuelta() {
        return devuelta;
    }

    public void setDevuelta(boolean devuelta) {
        this.devuelta = devuelta;
    }

    public DevolucionVenta getDevolucion() {
        return devolucion;
    }

    public void setDevolucion(DevolucionVenta devolucion) {
        this.devolucion = devolucion;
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
