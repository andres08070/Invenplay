package com.invenplay.demo.Servicio;

import com.invenplay.demo.BD.DevolucionRequest;
import com.invenplay.demo.BD.DevolucionVenta;
import com.invenplay.demo.BD.Fiado;
import com.invenplay.demo.BD.Inventario;
import com.invenplay.demo.BD.MovimientoInventario;
import com.invenplay.demo.BD.Usuario;
import com.invenplay.demo.BD.Venta;
import com.invenplay.demo.BD.VentaDetalle;
import com.invenplay.demo.Repositorio.RepositorioDevolucion;
import com.invenplay.demo.Repositorio.RepositorioEstado;
import com.invenplay.demo.Repositorio.RepositorioFiado;
import com.invenplay.demo.Repositorio.RepositorioInventario;
import com.invenplay.demo.Repositorio.RepositorioMovimientoInventario;
import com.invenplay.demo.Repositorio.RepositorioUsuario;
import com.invenplay.demo.Repositorio.RepositorioVenta;
import com.invenplay.demo.config.UsuarioSesion;
import com.invenplay.demo.config.ZonaHoraria;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Registra la devolución total de una venta.
 *
 * <p>Una devolución es una operación completa: repone el stock, deja el
 * movimiento de inventario, devuelve el dinero por la caja y marca la venta
 * para que no vuelva a contar en los reportes. Para un fiado pendiente no
 * sale dinero: se cancela la deuda. Si el fiado ya tenía abonos, se reembolsa
 * únicamente lo abonado.</p>
 */
@Service
public class DevolucionServicio {

    private static final String TIPO_ENTRADA = "ENTRADA";
    private static final String FIADO = "FIADO";
    private static final String EFECTIVO = "EFECTIVO";
    private static final String DIGITAL = "DIGITAL";
    private static final String REEMBOLSO_FISICO = CajaServicio.MEDIO_FISICO;
    private static final String REEMBOLSO_DIGITAL = CajaServicio.MEDIO_DIGITAL;
    private static final String SIN_REEMBOLSO = "SIN_REEMBOLSO";

    private final RepositorioDevolucion repositorioDevolucion;
    private final RepositorioVenta ventaRepositorio;
    private final RepositorioInventario repositorioInventario;
    private final RepositorioEstado repositorioEstado;
    private final RepositorioMovimientoInventario repositorioMovimiento;
    private final RepositorioFiado repositorioFiado;
    private final RepositorioUsuario repositorioUsuario;
    private final CajaServicio cajaServicio;
    private final ZonaHoraria zonaNegocio;

    @PersistenceContext
    private EntityManager entityManager;

    public DevolucionServicio(
            RepositorioDevolucion repositorioDevolucion,
            RepositorioVenta ventaRepositorio,
            RepositorioInventario repositorioInventario,
            RepositorioEstado repositorioEstado,
            RepositorioMovimientoInventario repositorioMovimiento,
            RepositorioFiado repositorioFiado,
            RepositorioUsuario repositorioUsuario,
            CajaServicio cajaServicio,
            ZonaHoraria zonaNegocio) {

        this.repositorioDevolucion = repositorioDevolucion;
        this.ventaRepositorio = ventaRepositorio;
        this.repositorioInventario = repositorioInventario;
        this.repositorioEstado = repositorioEstado;
        this.repositorioMovimiento = repositorioMovimiento;
        this.repositorioFiado = repositorioFiado;
        this.repositorioUsuario = repositorioUsuario;
        this.cajaServicio = cajaServicio;
        this.zonaNegocio = zonaNegocio;
    }

    @Transactional
    public DevolucionVenta registrar(Venta venta,
                                     DevolucionRequest solicitud,
                                     UsuarioSesion sesion) {

        if (venta == null || venta.getIdVenta() == null) {
            throw new IllegalArgumentException("La venta no existe");
        }
        if (venta.isDevuelta()
                || repositorioDevolucion.existsByVenta_IdVenta(venta.getIdVenta())) {
            throw new IllegalArgumentException(
                    "Esta venta ya fue devuelta");
        }
        if (venta.getUsuario() == null || venta.getEmpleado() == null) {
            throw new IllegalArgumentException(
                    "La venta no tiene empresa o local asociado");
        }
        if (solicitud == null) {
            throw new IllegalArgumentException("No se recibieron los datos de la devolución");
        }

        String devueltoPor = texto(solicitud.getDevueltoPor(), 120);
        if (devueltoPor.length() < 3) {
            throw new IllegalArgumentException(
                    "Escribe quién devuelve el producto (mínimo 3 caracteres)");
        }

        String documento = texto(solicitud.getDocumento(), 30);
        String motivo = texto(solicitud.getMotivo(), 300);
        if (motivo.length() < 5) {
            throw new IllegalArgumentException(
                    "Escribe el motivo de la devolución (mínimo 5 caracteres)");
        }
        if (venta.getDetalles() == null || venta.getDetalles().isEmpty()) {
            throw new IllegalArgumentException(
                    "La venta no tiene productos para devolver");
        }

        // Bloquea el local para que el reembolso y la reposición no se
        // crucen con una venta o un cierre de caja simultáneo.
        Usuario local = repositorioUsuario
                .findByIdParaCaja(venta.getEmpleado().getIdUsuario())
                .orElseThrow(() -> new IllegalArgumentException(
                        "El local de la venta no existe"));

        Fiado fiado = repositorioFiado
                .findByVenta_IdVenta(venta.getIdVenta())
                .orElse(null);

        if (fiado != null
                && FiadoServicio.ESTADO_DEVUELTO.equalsIgnoreCase(fiado.getEstado())) {
            throw new IllegalArgumentException(
                    "El crédito de esta venta ya fue devuelto");
        }

        BigDecimal total = valor(venta.getTotal());
        String reembolsoSugerido = SIN_REEMBOLSO;
        BigDecimal montoReembolso = BigDecimal.ZERO;

        if (FIADO.equalsIgnoreCase(venta.getMetodoPago())) {
            if (fiado == null) {
                throw new IllegalArgumentException(
                        "No se encontró el crédito asociado a esta venta");
            }

            BigDecimal pagado = valor(fiado.getMontoPagado());
            if (pagado.compareTo(BigDecimal.ZERO) > 0) {
                reembolsoSugerido = medioDeFiado(fiado.getMedioPago());
                montoReembolso = pagado;
            }
        } else if (EFECTIVO.equalsIgnoreCase(venta.getMetodoPago())) {
            reembolsoSugerido = REEMBOLSO_FISICO;
            montoReembolso = total;
        } else if (DIGITAL.equalsIgnoreCase(venta.getMetodoPago())) {
            reembolsoSugerido = REEMBOLSO_DIGITAL;
            montoReembolso = total;
        }

        String reembolso = SIN_REEMBOLSO;

        if (montoReembolso.compareTo(BigDecimal.ZERO) > 0) {
            String solicitado = normalizarReembolso(
                    solicitud.getMetodoReembolso());

            if (solicitado == null || SIN_REEMBOLSO.equals(solicitado)) {
                solicitado = reembolsoSugerido;
            }
            if (!REEMBOLSO_FISICO.equals(solicitado)
                    && !REEMBOLSO_DIGITAL.equals(solicitado)) {
                throw new IllegalArgumentException(
                        "Indica si la devolución se dio en efectivo o por transferencia");
            }

            reembolso = solicitado;
        }

        // El trigger de auditoría de inventario necesita saber quién hizo
        // la devolución antes de modificar el stock.
        entityManager.createNativeQuery(
                        "SELECT set_config('app.id_usuario_actual', :id, true)")
                .setParameter("id", String.valueOf(sesion.idUsuario()))
                .getSingleResult();

        for (VentaDetalle detalle : venta.getDetalles()) {
            if (detalle.getProducto() == null || detalle.getCantidad() == null) {
                throw new IllegalArgumentException(
                        "No se puede devolver un producto que ya fue eliminado del inventario");
            }

            // La venta se cargó en una transacción de lectura anterior. Se
            // vuelve a cargar el producto dentro de esta transacción para
            // poder modificar el stock y leer su estado sin proxies sueltos.
            Integer idProducto = detalle.getProducto().getIdProducto();
            Inventario producto = repositorioInventario.findById(idProducto)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Uno de los productos ya no existe en el inventario"));

            if (!producto.getUsuario().getIdUsuario()
                    .equals(venta.getUsuario().getIdUsuario())
                    || producto.getEmpleado() == null
                    || !producto.getEmpleado().getIdUsuario()
                            .equals(local.getIdUsuario())) {
                throw new IllegalArgumentException(
                        "Uno de los productos ya no pertenece al local de la venta");
            }

            BigDecimal cantidad = valor(detalle.getCantidad());
            if (cantidad.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            producto.setCantidad(valor(producto.getCantidad()).add(cantidad));
            if (producto.getEstado() != null
                    && "Agotado".equalsIgnoreCase(producto.getEstado().getNombre())) {
                producto.setEstado(estadoActivo());
            }
            repositorioInventario.save(producto);

            MovimientoInventario movimiento = new MovimientoInventario();
            movimiento.setIdProducto(producto.getIdProducto());
            movimiento.setProductoCodigo(producto.getCodigo());
            movimiento.setProductoNombre(producto.getNombre());
            movimiento.setIdUsuario(venta.getUsuario().getIdUsuario());
            movimiento.setIdEmpleado(local.getIdUsuario());
            movimiento.setTipo(TIPO_ENTRADA);
            movimiento.setCantidad(cantidad);
            movimiento.setMotivo(recortar(
                    "Devolución venta #" + venta.getIdVenta()
                            + " · " + devueltoPor + ": " + motivo, 300));
            movimiento.setFecha(OffsetDateTime.now(zonaNegocio.zona()));
            repositorioMovimiento.save(movimiento);
        }

        if (!SIN_REEMBOLSO.equals(reembolso)
                && montoReembolso.compareTo(BigDecimal.ZERO) > 0) {
            cajaServicio.registrarDevolucion(
                    venta, reembolso, montoReembolso,
                    recortar("Devolución venta #" + venta.getIdVenta()
                            + " · " + devueltoPor, 200));
        }

        if (fiado != null) {
            fiado.setEstado(FiadoServicio.ESTADO_DEVUELTO);
            repositorioFiado.saveAndFlush(fiado);
        }

        venta.setDevuelta(true);
        ventaRepositorio.saveAndFlush(venta);

        DevolucionVenta devolucion = new DevolucionVenta();
        devolucion.setVenta(venta);
        devolucion.setUsuario(venta.getUsuario());
        devolucion.setEmpleado(local);
        devolucion.setVendedor(procesador(sesion));
        devolucion.setDevueltoPor(devueltoPor);
        devolucion.setDocumento(documento.isEmpty() ? null : documento);
        devolucion.setMotivo(motivo);
        devolucion.setMetodoReembolso(reembolso);
        devolucion.setMonto(montoReembolso.setScale(2));
        devolucion.setFecha(OffsetDateTime.now(zonaNegocio.zona()));

        DevolucionVenta guardada = repositorioDevolucion.saveAndFlush(devolucion);
        venta.setDevolucion(guardada);

        return guardada;
    }

    private Usuario procesador(UsuarioSesion sesion) {
        if (sesion == null || sesion.idUsuario() == null) {
            return null;
        }
        return repositorioUsuario.findByIdUsuario(sesion.idUsuario()).orElse(null);
    }

    private String medioDeFiado(String medio) {
        if (CajaServicio.MEDIO_FISICO.equalsIgnoreCase(medio)) {
            return REEMBOLSO_FISICO;
        }
        if (CajaServicio.MEDIO_DIGITAL.equalsIgnoreCase(medio)) {
            return REEMBOLSO_DIGITAL;
        }
        throw new IllegalArgumentException(
                "No se puede determinar el medio de reembolso del crédito");
    }

    /**
     * Acepta los nombres del dashboard y los históricos. Devuelve null
     * cuando el cliente no eligió una forma y se debe usar la sugerida por
     * la venta.
     */
    private String normalizarReembolso(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }

        return switch (valor.trim().toUpperCase()) {
            case "FISICO", "EFECTIVO" -> REEMBOLSO_FISICO;
            case "DIGITAL", "TRANSFERENCIA" -> REEMBOLSO_DIGITAL;
            case "SIN_REEMBOLSO" -> SIN_REEMBOLSO;
            default -> valor.trim().toUpperCase();
        };
    }

    private com.invenplay.demo.BD.Estado estadoActivo() {
        return repositorioEstado.findByNombreIgnoreCase("Activo")
                .orElseThrow(() -> new IllegalStateException(
                        "No existe el estado Activo en la base de datos"));
    }

    private BigDecimal valor(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private String texto(String valor, int maximo) {
        String limpio = valor == null ? "" : valor.trim();
        if (limpio.length() > maximo) {
            limpio = limpio.substring(0, maximo);
        }
        return limpio;
    }

    private String recortar(String valor, int maximo) {
        return valor.length() <= maximo
                ? valor
                : valor.substring(0, maximo);
    }
}
